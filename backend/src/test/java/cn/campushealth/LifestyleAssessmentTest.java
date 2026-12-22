// 【后端测试】【健康评估】单测核对维度等权、缺答、分档临界值和无效评分配置。
package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.campushealth.Database.*;

// 【后端测试】测试入口 · 数据库完整性与评分准确性测试
class LifestyleAssessmentTest {
    final LifestyleAssessment model=new LifestyleAssessment();
    Map<String,Object> question(String id,String dimension,List<Integer> scores){
        return map("id",id,"title",id,"type","单选","required",true,"options",List.of("选项A","选项B"),"scoring",map("dimension",dimension,"scores",scores));
    }
    List<Map<String,Object>> questions(){
        return new ArrayList<>(List.of(question("s","sleep",List.of(0,100)),question("a","activity",List.of(0,100)),question("n","nutrition",List.of(0,100)),question("r","recovery",List.of(100,0))));
    }
    @Test void respectsDirectionAndEqualDimensionWeights(){
        var questions=questions();questions.add(question("s2","sleep",List.of(0,100)));
        var result=model.calculate(questions,map("s","选项B","s2","选项A","a","选项B","n","选项B","r","选项B"));
        // Sleep is 50; the other dimensions are 100, 100, 0. Equal weighting rounds 62.5 to 63.
        assertEquals(63,result.get("score"));assertEquals("建议调整",result.get("level"));
    }
    @Test void incompleteInformationNeverBecomesZeroOrHealthy(){
        var result=model.calculate(questions(),map("s","选项B","n","选项B","r","选项A"));
        assertNull(result.get("score"));assertEquals("资料待补充",result.get("level"));
        var dimensions=(List<?>)result.get("dimensions");assertNull(((Map<?,?>)dimensions.get(1)).get("score"));assertEquals(100,((Map<?,?>)dimensions.getFirst()).get("score"));
    }
    @Test void thresholdsHaveExplicitBoundaries(){
        assertEquals("资料待补充",model.level(null));assertEquals("优先关注",model.level(0));assertEquals("优先关注",model.level(59));
        assertEquals("建议调整",model.level(60));assertEquals("建议调整",model.level(79));assertEquals("习惯较稳定",model.level(80));assertEquals("习惯较稳定",model.level(100));
    }
    @Test void invalidConfigurationCannotBePublished(){
        assertDoesNotThrow(()->model.validate(questions()));
        var missing=questions();missing.removeLast();assertThrows(ApiException.class,()->model.validate(missing));
        var invalid=questions();invalid.getFirst().put("scoring",map("dimension","sleep","scores",List.of(Double.NaN,100)));assertThrows(ApiException.class,()->model.validate(invalid));
    }
}
