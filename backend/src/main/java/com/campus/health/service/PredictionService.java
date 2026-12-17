package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.DiseasePrediction;
import com.campus.health.entity.Student;
import com.campus.health.mapper.DiseasePredictionMapper;
import com.campus.health.vo.PredictionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 病情预测：基于症状关键词的规则匹配模型
 */
@Service
@RequiredArgsConstructor
public class PredictionService extends ServiceImpl<DiseasePredictionMapper, DiseasePrediction> {

    private final UserLookupService lookupService;

    /** 疾病-症状关键词库，可按需扩充 */
    private static final List<Rule> RULES = List.of(
            new Rule("上呼吸道感染", "呼吸内科", List.of("咳嗽", "发热", "咽痛", "流鼻涕", "鼻塞", "畏寒"),
                    "多休息、多饮温水，体温超过 38.5℃ 或症状加重请到呼吸内科就诊"),
            new Rule("过敏性鼻炎", "耳鼻喉科", List.of("打喷嚏", "鼻痒", "流清涕", "鼻塞", "眼痒"),
                    "避免接触花粉、尘螨等过敏原，必要时使用抗过敏药物"),
            new Rule("急性胃肠炎", "消化内科", List.of("腹泻", "腹痛", "恶心", "呕吐", "食欲不振"),
                    "清淡饮食、补充口服补液盐，持续腹泻或高热请及时就诊"),
            new Rule("偏头痛 / 紧张性头痛", "神经内科", List.of("头痛", "头晕", "太阳穴", "失眠", "压力大"),
                    "规律作息、减少熬夜与长时间用眼，反复发作建议神经内科就诊"),
            new Rule("视力疲劳 / 屈光不正", "眼科", List.of("视力下降", "眼干", "眼疲劳", "看不清", "眼睛酸胀"),
                    "控制电子产品使用时长，每用眼 40 分钟休息 10 分钟"),
            new Rule("缺铁性贫血倾向", "血液科", List.of("乏力", "头晕", "面色苍白", "心悸", "注意力不集中"),
                    "增加瘦肉、动物肝脏等含铁食物，建议查血常规明确诊断"),
            new Rule("焦虑 / 情绪困扰", "心理科", List.of("焦虑", "情绪低落", "烦躁", "失眠", "兴趣减退"),
                    "可预约学校心理健康中心访谈，保持运动与社交，必要时寻求专业帮助"),
            new Rule("颈椎病 / 腰肌劳损", "骨科", List.of("颈痛", "肩痛", "手麻", "腰痛", "久坐"),
                    "纠正坐姿、每小时起身活动，可做颈部与腰背肌功能锻炼"),
            new Rule("高血压风险", "心血管内科", List.of("血压高", "头胀", "心悸", "耳鸣", "后颈发紧"),
                    "低盐低脂饮食、规律监测血压，建议到心血管内科评估"),
            new Rule("皮肤过敏 / 湿疹", "皮肤科", List.of("皮疹", "瘙痒", "红斑", "脱皮"),
                    "避免搔抓与热水烫洗，记录可疑接触物，必要时外用药物")
    );

    /**
     * 症状分析：返回最匹配的预测结果
     */
    public AnalyzeResult analyze(String symptoms) {
        if (!StringUtils.hasText(symptoms)) {
            throw new BusinessException("请先描述您的症状");
        }
        String text = symptoms.replace(" ", "");
        Rule best = null;
        int bestHit = 0;
        for (Rule rule : RULES) {
            int hit = (int) rule.keywords().stream().filter(text::contains).count();
            if (hit > bestHit) {
                bestHit = hit;
                best = rule;
            }
        }
        if (best == null) {
            return new AnalyzeResult("暂未匹配到明确病种", 0D, "低", "综合内科",
                    "症状描述较为笼统，建议补充具体不适部位与持续时间，或直接发起健康问诊由医生判断");
        }
        double probability = Math.min(95D, Math.round(bestHit * 100D / best.keywords().size() * 1.6));
        String risk = text.contains("剧烈") || text.contains("高烧") || text.contains("昏迷") || text.contains("出血")
                ? "高" : (bestHit >= 3 ? "中" : "低");
        String suggestion = risk.equals("高")
                ? "症状中存在危险信号，请尽快前往医院就诊或拨打校医院急诊电话。"
                : best.suggestion();
        return new AnalyzeResult(best.disease(), probability, risk, best.department(), suggestion);
    }

    /** 执行预测并写入档案 */
    public DiseasePrediction predict(Long studentId, String symptoms) {
        AnalyzeResult result = analyze(symptoms);
        DiseasePrediction prediction = new DiseasePrediction();
        prediction.setStudentId(studentId);
        prediction.setSymptoms(symptoms);
        prediction.setDiseaseName(result.diseaseName());
        prediction.setProbability(result.probability());
        prediction.setRiskLevel(result.riskLevel());
        prediction.setDepartment(result.department());
        prediction.setSuggestion(result.suggestion());
        save(prediction);
        return prediction;
    }

    public Page<PredictionVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<DiseasePrediction> wrapper = Wrappers.<DiseasePrediction>lambdaQuery()
                .eq(query.getStudentId() != null, DiseasePrediction::getStudentId, query.getStudentId())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(DiseasePrediction::getDiseaseName, query.getKeyword())
                        .or().like(DiseasePrediction::getSymptoms, query.getKeyword()));
        wrapper.orderByDesc(DiseasePrediction::getCreateTime);
        Page<DiseasePrediction> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<PredictionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    /** 风险最高的记录，用于首页预警 */
    public List<PredictionVO> highRiskList() {
        List<DiseasePrediction> list = list(Wrappers.<DiseasePrediction>lambdaQuery()
                .eq(DiseasePrediction::getRiskLevel, "高")
                .orderByDesc(DiseasePrediction::getCreateTime)
                .last("limit 5"));
        return toVOList(list);
    }

    private List<PredictionVO> toVOList(List<DiseasePrediction> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(list.stream().map(DiseasePrediction::getStudentId).toList());
        return list.stream().sorted(Comparator.comparing(DiseasePrediction::getCreateTime).reversed())
                .map(item -> {
                    PredictionVO vo = new PredictionVO();
                    BeanUtils.copyProperties(item, vo);
                    Student student = students.get(item.getStudentId());
                    if (student != null) {
                        vo.setStudentName(student.getName());
                        vo.setStudentNo(student.getStudentNo());
                        vo.setCollege(student.getCollege());
                    }
                    return vo;
                }).toList();
    }

    private record Rule(String disease, String department, List<String> keywords, String suggestion) {
    }

    public record AnalyzeResult(String diseaseName, Double probability, String riskLevel,
                                String department, String suggestion) {
    }
}
