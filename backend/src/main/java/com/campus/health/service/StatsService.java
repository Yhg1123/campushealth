package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.health.common.CacheNames;
import com.campus.health.entity.CheckupAppointment;
import com.campus.health.entity.Consultation;
import com.campus.health.entity.HealthRating;
import com.campus.health.entity.SurveyAnswer;
import com.campus.health.mapper.CheckupAppointmentMapper;
import com.campus.health.mapper.ConsultationMapper;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.mapper.HealthRatingMapper;
import com.campus.health.mapper.HealthRecordMapper;
import com.campus.health.mapper.QuestionnaireMapper;
import com.campus.health.mapper.StudentMapper;
import com.campus.health.mapper.SurveyAnswerMapper;
import com.campus.health.vo.DashboardVO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * 首页统计
 *
 * <p>性能优化两层：① 看板由 20+ 次 COUNT 聚合而成，全部串行执行耗时明显，
 * 这里按"指标组"拆分后用 {@link CompletableFuture} 在线程池中并行聚合；
 * ② 结果写入 Redis 缓存 60 秒（{@link CacheNames#DASHBOARD}），
 * 首页刷新不会反复压数据库，管理端需要最新数据时可通过 refresh 参数强制刷新。</p>
 */
@Service
public class StatsService {

    private final StudentMapper studentMapper;
    private final DoctorMapper doctorMapper;
    private final CheckupAppointmentMapper appointmentMapper;
    private final ConsultationMapper consultationMapper;
    private final HealthRecordMapper recordMapper;
    private final QuestionnaireMapper questionnaireMapper;
    private final SurveyAnswerMapper surveyAnswerMapper;
    private final HealthRatingMapper ratingMapper;

    /** 业务线程池，看板各组指标并行执行 */
    private final Executor executor;

    public StatsService(StudentMapper studentMapper,
                        DoctorMapper doctorMapper,
                        CheckupAppointmentMapper appointmentMapper,
                        ConsultationMapper consultationMapper,
                        HealthRecordMapper recordMapper,
                        QuestionnaireMapper questionnaireMapper,
                        SurveyAnswerMapper surveyAnswerMapper,
                        HealthRatingMapper ratingMapper,
                        @Qualifier("healthExecutor") Executor executor) {
        this.studentMapper = studentMapper;
        this.doctorMapper = doctorMapper;
        this.appointmentMapper = appointmentMapper;
        this.consultationMapper = consultationMapper;
        this.recordMapper = recordMapper;
        this.questionnaireMapper = questionnaireMapper;
        this.surveyAnswerMapper = surveyAnswerMapper;
        this.ratingMapper = ratingMapper;
        this.executor = executor;
    }

    @Cacheable(cacheNames = CacheNames.DASHBOARD, key = "'admin'", sync = true)
    public DashboardVO dashboard() {
        // ① 总量指标：6 个 COUNT 并行
        CompletableFuture<Long> studentCount = async(() -> studentMapper.selectCount(null));
        CompletableFuture<Long> doctorCount = async(() -> doctorMapper.selectCount(null));
        CompletableFuture<Long> appointmentCount = async(() -> appointmentMapper.selectCount(null));
        CompletableFuture<Long> consultationCount = async(() -> consultationMapper.selectCount(null));
        CompletableFuture<Long> recordCount = async(() -> recordMapper.selectCount(null));
        CompletableFuture<Long> questionnaireCount = async(() -> questionnaireMapper.selectCount(null));

        // ② 待处理事项：3 个 COUNT 并行
        CompletableFuture<Long> pendingAppointment = async(() -> appointmentMapper.selectCount(
                Wrappers.<CheckupAppointment>lambdaQuery().eq(CheckupAppointment::getStatus, 0)));
        CompletableFuture<Long> pendingConsultation = async(() -> consultationMapper.selectCount(
                Wrappers.<Consultation>lambdaQuery().eq(Consultation::getStatus, 0)));
        CompletableFuture<Long> pendingSurveyAnswer = async(() -> surveyAnswerMapper.selectCount(
                Wrappers.<SurveyAnswer>lambdaQuery().eq(SurveyAnswer::getStatus, 0)));

        // ③ 评级分布（一次分组查询）
        CompletableFuture<List<Map<String, Object>>> ratingDistribution = async(() -> groupCount(
                ratingMapper.selectMaps(new QueryWrapper<HealthRating>()
                        .select("level as name", "count(*) as value")
                        .groupBy("level")), "A/B/C/D"));

        // ④ 预约状态分布：5 个 COUNT 并行
        LinkedHashMap<Integer, String> appointmentStatus = new LinkedHashMap<>();
        appointmentStatus.put(0, "待审核");
        appointmentStatus.put(1, "已通过");
        appointmentStatus.put(2, "已驳回");
        appointmentStatus.put(3, "已完成");
        appointmentStatus.put(4, "已取消");
        CompletableFuture<List<Map<String, Object>>> appointmentDistribution = distribution(
                appointmentStatus,
                status -> appointmentMapper.selectCount(Wrappers.<CheckupAppointment>lambdaQuery()
                        .eq(CheckupAppointment::getStatus, status)));

        // ⑤ 问诊状态分布：4 个 COUNT 并行
        LinkedHashMap<Integer, String> consultationStatus = new LinkedHashMap<>();
        consultationStatus.put(0, "待接诊");
        consultationStatus.put(1, "问诊中");
        consultationStatus.put(2, "已完成");
        consultationStatus.put(3, "已取消");
        CompletableFuture<List<Map<String, Object>>> consultationDistribution = distribution(
                consultationStatus,
                status -> consultationMapper.selectCount(Wrappers.<Consultation>lambdaQuery()
                        .eq(Consultation::getStatus, status)));

        // ⑥ 近 7 天趋势：7 个 COUNT 并行
        CompletableFuture<List<Map<String, Object>>> trend = trend();

        DashboardVO vo = new DashboardVO();
        vo.setStudentCount(studentCount.join());
        vo.setDoctorCount(doctorCount.join());
        vo.setAppointmentCount(appointmentCount.join());
        vo.setConsultationCount(consultationCount.join());
        vo.setRecordCount(recordCount.join());
        vo.setQuestionnaireCount(questionnaireCount.join());
        vo.setPendingAppointment(pendingAppointment.join());
        vo.setPendingConsultation(pendingConsultation.join());
        vo.setPendingSurveyAnswer(pendingSurveyAnswer.join());
        vo.setRatingDistribution(ratingDistribution.join());
        vo.setAppointmentDistribution(appointmentDistribution.join());
        vo.setConsultationDistribution(consultationDistribution.join());
        vo.setAppointmentTrend(trend.join());
        return vo;
    }

    /** 学生个人看板：按学生维度缓存 60 秒 */
    @Cacheable(cacheNames = CacheNames.DASHBOARD, key = "'student:' + #studentId", sync = true)
    public Map<String, Object> studentDashboard(Long studentId) {
        CompletableFuture<Long> appointmentCount = async(() -> appointmentMapper.selectCount(
                Wrappers.<CheckupAppointment>lambdaQuery().eq(CheckupAppointment::getStudentId, studentId)));
        CompletableFuture<Long> consultationCount = async(() -> consultationMapper.selectCount(
                Wrappers.<Consultation>lambdaQuery().eq(Consultation::getStudentId, studentId)));
        CompletableFuture<Long> recordCount = async(() -> recordMapper.selectCount(
                Wrappers.<com.campus.health.entity.HealthRecord>lambdaQuery()
                        .eq(com.campus.health.entity.HealthRecord::getStudentId, studentId)));
        CompletableFuture<Long> answerCount = async(() -> surveyAnswerMapper.selectCount(
                Wrappers.<SurveyAnswer>lambdaQuery().eq(SurveyAnswer::getStudentId, studentId)));
        CompletableFuture<List<Map<String, Object>>> ratingDistribution = async(() -> groupCount(
                ratingMapper.selectMaps(new QueryWrapper<HealthRating>()
                        .select("level as name", "count(*) as value")
                        .eq("student_id", studentId)
                        .groupBy("level")), "A/B/C/D"));

        Map<String, Object> data = new HashMap<>();
        data.put("appointmentCount", appointmentCount.join());
        data.put("consultationCount", consultationCount.join());
        data.put("recordCount", recordCount.join());
        data.put("answerCount", answerCount.join());
        data.put("ratingDistribution", ratingDistribution.join());
        return data;
    }

    private <T> CompletableFuture<T> async(java.util.function.Supplier<T> supplier) {
        return CompletableFuture.supplyAsync(supplier, executor);
    }

    /** 按状态枚举并行统计分布 */
    private CompletableFuture<List<Map<String, Object>>> distribution(
            LinkedHashMap<Integer, String> statuses,
            java.util.function.Function<Integer, Long> counter) {
        List<CompletableFuture<Map<String, Object>>> tasks = new ArrayList<>();
        statuses.forEach((status, label) -> tasks.add(async(() -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", label);
            item.put("value", counter.apply(status));
            return item;
        })));
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new))
                .thenApply(v -> tasks.stream().map(CompletableFuture::join).toList());
    }

    /** 近 7 天预约趋势，7 天并行统计 */
    private CompletableFuture<List<Map<String, Object>>> trend() {
        List<CompletableFuture<Map<String, Object>>> tasks = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            tasks.add(async(() -> {
                Long count = appointmentMapper.selectCount(Wrappers.<CheckupAppointment>lambdaQuery()
                        .eq(CheckupAppointment::getAppointmentDate, date));
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", date.toString().substring(5));
                item.put("value", count);
                return item;
            }));
        }
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new))
                .thenApply(v -> tasks.stream().map(CompletableFuture::join).toList());
    }

    private List<Map<String, Object>> groupCount(List<Map<String, Object>> rows, String order) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (String key : order.split("/")) {
            map.put(key, 0L);
        }
        for (Map<String, Object> row : rows) {
            Object name = row.get("name");
            Object value = row.get("value");
            if (name != null) {
                map.put(name.toString(), value == null ? 0L : Long.parseLong(value.toString()));
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        map.forEach((key, value) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", key);
            item.put("value", value);
            result.add(item);
        });
        return result;
    }
}
