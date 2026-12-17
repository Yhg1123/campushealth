package com.campus.health.service;

import com.campus.health.common.BusinessException;
import com.campus.health.entity.HealthRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 健康评级算法单元测试：五项指标加权 + 等级阈值 + 建议文案
 */
class HealthRatingServiceEvaluateTest {

    private HealthRatingService service;

    @BeforeEach
    void setUp() {
        // evaluate 为纯算法，不依赖 Mapper 与查询服务
        service = new HealthRatingService(null, null);
    }

    private HealthRecord record(Double bmi, String bp, Integer hr, Double sugar, Double vision) {
        HealthRecord r = new HealthRecord();
        r.setStudentId(1L);
        r.setBmi(bmi);
        r.setBloodPressure(bp);
        r.setHeartRate(hr);
        r.setBloodSugar(sugar);
        r.setVisionLeft(vision);
        r.setVisionRight(vision);
        return r;
    }

    @Test
    @DisplayName("全部指标正常：满分 100，评级 A")
    void allNormal() {
        HealthRatingService.Result result = service.evaluate(record(21.5, "118/76", 72, 5.2, 5.0));
        assertThat(result.score()).isEqualTo(100);
        assertThat(result.level()).isEqualTo("A");
        assertThat(result.suggestion()).startsWith("身体状况良好");
    }

    @Test
    @DisplayName("轻度异常：偏轻体重 + 临界血压 + 心率偏快，评级 C")
    void mildAbnormal() {
        HealthRatingService.Result result = service.evaluate(record(17.5, "150/95", 105, 6.8, 4.6));
        assertThat(result.score()).isEqualTo(22 + 16 + 13 + 10 + 7);
        assertThat(result.level()).isEqualTo("C");
        assertThat(result.suggestion())
                .contains("体重偏轻")
                .contains("血压处于临界偏高")
                .contains("视力轻度下降");
    }

    @Test
    @DisplayName("多项严重异常：评级 D 并提示尽快就医")
    void severe() {
        HealthRatingService.Result result = service.evaluate(record(30.0, "170/110", 130, 9.0, 3.0));
        assertThat(result.score()).isEqualTo(12 + 8 + 7 + 5 + 2);
        assertThat(result.level()).isEqualTo("D");
        assertThat(result.suggestion()).contains("肥胖").contains("血压异常").contains("内分泌科");
    }

    @Test
    @DisplayName("既无 BMI 也无体检数据：0 分 D 级，不抛异常")
    void emptyRecord() {
        HealthRatingService.Result result = service.evaluate(new HealthRecord());
        assertThat(result.score()).isZero();
        assertThat(result.level()).isEqualTo("D");
        assertThat(result.suggestion()).contains("尽快到医院");
    }

    @Test
    @DisplayName("身高体重可自动换算 BMI，血压格式非法时跳过该项")
    void bmiDerivedAndBadPressure() {
        HealthRecord r = new HealthRecord();
        r.setHeight(175.0);
        r.setWeight(70.0);
        r.setBloodPressure("未知");
        r.setHeartRate(80);
        r.setBloodSugar(5.0);
        r.setVisionLeft(5.1);
        r.setVisionRight(5.1);

        HealthRatingService.Result result = service.evaluate(r);
        // BMI = 70 / 1.75^2 ≈ 22.86 → 30 分；血压跳过；心率 20；血糖 15；视力 10
        assertThat(result.score()).isEqualTo(75);
        assertThat(result.level()).isEqualTo("B");
    }

    @Test
    @DisplayName("视力取左右眼较差的一侧计分")
    void visionUsesWorseEye() {
        HealthRecord r = record(21.0, "120/80", 70, 5.0, 5.0);
        r.setVisionLeft(3.8);
        HealthRatingService.Result result = service.evaluate(r);
        assertThat(result.score()).isEqualTo(30 + 25 + 20 + 15 + 2);
        assertThat(result.suggestion()).contains("视力严重下降");
    }

    @Test
    @DisplayName("生成评级时缺少体检记录主键抛业务异常")
    void generateWithoutRecordId() {
        HealthRecord r = new HealthRecord();
        assertThatThrownBy(() -> service.generateForRecord(r, 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("体检记录不存在");
    }
}
