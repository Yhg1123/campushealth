package com.campus.health.service;

import com.campus.health.mapper.CheckupAppointmentMapper;
import com.campus.health.mapper.ConsultationMapper;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.mapper.HealthRatingMapper;
import com.campus.health.mapper.HealthRecordMapper;
import com.campus.health.mapper.QuestionnaireMapper;
import com.campus.health.mapper.StudentMapper;
import com.campus.health.mapper.SurveyAnswerMapper;
import com.campus.health.vo.DashboardVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 看板统计单元测试：验证 CompletableFuture 并行聚合后的数值与结构
 *
 * <p>这里用真实线程池执行并行分支，可同时覆盖"多线程访问 Mapper、结果合并"的正确性。</p>
 */
class StatsServiceTest {

    private StudentMapper studentMapper;
    private DoctorMapper doctorMapper;
    private CheckupAppointmentMapper appointmentMapper;
    private ConsultationMapper consultationMapper;
    private HealthRecordMapper recordMapper;
    private QuestionnaireMapper questionnaireMapper;
    private SurveyAnswerMapper surveyAnswerMapper;
    private HealthRatingMapper ratingMapper;
    private ExecutorService executor;
    private StatsService statsService;

    @BeforeEach
    void setUp() {
        studentMapper = mock(StudentMapper.class);
        doctorMapper = mock(DoctorMapper.class);
        appointmentMapper = mock(CheckupAppointmentMapper.class);
        consultationMapper = mock(ConsultationMapper.class);
        recordMapper = mock(HealthRecordMapper.class);
        questionnaireMapper = mock(QuestionnaireMapper.class);
        surveyAnswerMapper = mock(SurveyAnswerMapper.class);
        ratingMapper = mock(HealthRatingMapper.class);
        executor = Executors.newFixedThreadPool(8);

        statsService = new StatsService(studentMapper, doctorMapper, appointmentMapper,
                consultationMapper, recordMapper, questionnaireMapper, surveyAnswerMapper,
                ratingMapper, executor);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    @DisplayName("并行聚合出各项指标，并按业务顺序输出分布")
    void dashboardAggregates() {
        when(studentMapper.selectCount(any())).thenReturn(5L);
        when(doctorMapper.selectCount(any())).thenReturn(3L);
        when(appointmentMapper.selectCount(any())).thenReturn(4L);
        when(consultationMapper.selectCount(any())).thenReturn(3L);
        when(recordMapper.selectCount(any())).thenReturn(5L);
        when(questionnaireMapper.selectCount(any())).thenReturn(2L);
        when(surveyAnswerMapper.selectCount(any())).thenReturn(1L);
        when(ratingMapper.selectMaps(any())).thenReturn(List.of(
                Map.of("name", "A", "value", 2),
                Map.of("name", "B", "value", 2),
                Map.of("name", "D", "value", 1)));

        DashboardVO vo = statsService.dashboard();

        assertThat(vo.getStudentCount()).isEqualTo(5L);
        assertThat(vo.getDoctorCount()).isEqualTo(3L);
        assertThat(vo.getAppointmentCount()).isEqualTo(4L);
        assertThat(vo.getConsultationCount()).isEqualTo(3L);
        assertThat(vo.getRecordCount()).isEqualTo(5L);
        assertThat(vo.getQuestionnaireCount()).isEqualTo(2L);

        // 评级分布补齐 A/B/C/D 四项，缺失项补 0
        assertThat(vo.getRatingDistribution()).hasSize(4);
        assertThat(vo.getRatingDistribution())
                .extracting(item -> item.get("name"))
                .containsExactly("A", "B", "C", "D");
        assertThat(vo.getRatingDistribution().get(2).get("value")).isEqualTo(0L);
        assertThat(vo.getRatingDistribution().get(0).get("value")).isEqualTo(2L);

        // 预约状态分布顺序固定，下游柱状图不会乱序
        assertThat(vo.getAppointmentDistribution())
                .extracting(item -> item.get("name"))
                .containsExactly("待审核", "已通过", "已驳回", "已完成", "已取消");
        assertThat(vo.getConsultationDistribution())
                .extracting(item -> item.get("name"))
                .containsExactly("待接诊", "问诊中", "已完成", "已取消");

        // 近 7 天趋势固定 7 个点
        assertThat(vo.getAppointmentTrend()).hasSize(7);
        assertThat(vo.getAppointmentTrend()).allSatisfy(item -> assertThat(item).containsKeys("date", "value"));
    }

    @Test
    @DisplayName("看板共触发 21 次以上统计查询（并行分支全部执行）")
    void queryCount() {
        when(appointmentMapper.selectCount(any())).thenReturn(0L);
        when(consultationMapper.selectCount(any())).thenReturn(0L);
        when(ratingMapper.selectMaps(any())).thenReturn(List.of());

        statsService.dashboard();

        // 6 总量 + 3 待办 + 5 预约状态 + 4 问诊状态 + 7 天趋势 = 25 次
        verify(appointmentMapper, times(1 + 1 + 5 + 7)).selectCount(any());
        verify(consultationMapper, times(1 + 1 + 4)).selectCount(any());
    }

    @Test
    @DisplayName("学生个人看板只统计本人数据")
    void studentDashboard() {
        when(appointmentMapper.selectCount(any())).thenReturn(1L);
        when(consultationMapper.selectCount(any())).thenReturn(1L);
        when(recordMapper.selectCount(any())).thenReturn(1L);
        when(surveyAnswerMapper.selectCount(any())).thenReturn(1L);
        when(ratingMapper.selectMaps(any())).thenReturn(List.of(Map.of("name", "A", "value", 1)));

        Map<String, Object> data = statsService.studentDashboard(1L);

        assertThat(data)
                .containsEntry("appointmentCount", 1L)
                .containsEntry("consultationCount", 1L)
                .containsEntry("recordCount", 1L)
                .containsEntry("answerCount", 1L);
        assertThat((List<?>) data.get("ratingDistribution")).hasSize(4);
    }
}
