package com.campus.health.service;

import com.campus.health.common.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 病情预测规则引擎单元测试
 */
class PredictionServiceAnalyzeTest {

    private PredictionService service;

    @BeforeEach
    void setUp() {
        service = new PredictionService(null);
    }

    @Test
    @DisplayName("命中多个关键词：识别为上呼吸道感染并给出中等风险")
    void respiratoryMatch() {
        PredictionService.AnalyzeResult result = service.analyze("咳嗽 发热 咽痛 两天了");
        assertThat(result.diseaseName()).isEqualTo("上呼吸道感染");
        assertThat(result.department()).isEqualTo("呼吸内科");
        assertThat(result.riskLevel()).isEqualTo("中");
        assertThat(result.probability()).isBetween(1.0, 95.0);
    }

    @Test
    @DisplayName("出现危险信号词时风险直接升级为高")
    void dangerSignal() {
        PredictionService.AnalyzeResult result = service.analyze("剧烈头痛 伴有呕吐");
        assertThat(result.riskLevel()).isEqualTo("高");
        assertThat(result.suggestion()).contains("危险信号");
    }

    @Test
    @DisplayName("关键词不足时风险为低")
    void lowRisk() {
        PredictionService.AnalyzeResult result = service.analyze("有点头晕");
        assertThat(result.riskLevel()).isEqualTo("低");
        assertThat(result.diseaseName()).isIn("偏头痛 / 紧张性头痛", "缺铁性贫血倾向");
    }

    @Test
    @DisplayName("无匹配病种时给出兜底建议而非报错")
    void noMatch() {
        PredictionService.AnalyzeResult result = service.analyze("今天状态一般");
        assertThat(result.diseaseName()).isEqualTo("暂未匹配到明确病种");
        assertThat(result.probability()).isZero();
        assertThat(result.department()).isEqualTo("综合内科");
    }

    @Test
    @DisplayName("空症状描述拒绝分析")
    void blankSymptoms() {
        assertThatThrownBy(() -> service.analyze("   "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("症状");
        assertThatThrownBy(() -> service.analyze(null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("概率封顶 95%，不会出现 100% 的绝对结论")
    void probabilityCeiling() {
        PredictionService.AnalyzeResult result = service.analyze(
                "皮疹 瘙痒 红斑 脱皮 反复发作");
        assertThat(result.probability()).isLessThanOrEqualTo(95.0);
        assertThat(result.diseaseName()).isEqualTo("皮肤过敏 / 湿疹");
    }
}
