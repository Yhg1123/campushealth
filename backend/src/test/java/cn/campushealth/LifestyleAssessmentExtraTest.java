package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.campushealth.Database.*;

/** 补充边界用例：四维评估的缺项、取整、答案校验与建议生成。 */
class LifestyleAssessmentExtraTest {
    final LifestyleAssessment model=new LifestyleAssessment();
    Map<String,Object> question(String id,String dimension,List<Integer> scores){
        return map("id",id,"title",id,"type","单选","required",true,"options",List.of("选项A","选项B"),"scoring",map("dimension",dimension,"scores",scores));
    }
    List<Map<String,Object>> questions(){
        return new ArrayList<>(List.of(question("s","sleep",List.of(0,100)),question("a","activity",List.of(0,100)),question("n","nutrition",List.of(0,100)),question("r","recovery",List.of(100,0))));
    }
    Map<String,Object> fullAnswers(){return map("s","选项B","a","选项B","n","选项B","r","选项B");}

    @Test void emptyAnswersProduceNoScoreAndMissingLevel(){
        var result=model.calculate(questions(),map());
        assertNull(result.get("score"));
        assertEquals("资料待补充",result.get("level"));
        var dimensions=(List<?>)result.get("dimensions");
        assertEquals(4,dimensions.size());
        for(Object dimension:dimensions)assertNull(((Map<?,?>)dimension).get("score"));
    }

    @Test void oneMissingDimensionGivesNullTotalButKeepsOtherDimensions(){
        var answers=fullAnswers();answers.remove("a");
        var result=model.calculate(questions(),answers);
        assertNull(result.get("score"));
        var dimensions=(List<?>)result.get("dimensions");
        assertEquals(100,((Map<?,?>)dimensions.get(0)).get("score"));
        assertNull(((Map<?,?>)dimensions.get(1)).get("score"));
        assertEquals(100,((Map<?,?>)dimensions.get(2)).get("score"));
        assertEquals(0,((Map<?,?>)dimensions.get(3)).get("score"));
    }

    @Test void twoQuestionsInOneDimensionAverageAndHalfUpRounding(){
        var questions=questions();
        questions.add(question("s2","sleep",List.of(50,100)));
        var answers=fullAnswers();answers.put("s2","选项A");
        var result=model.calculate(questions,answers);
        var dimensions=(List<?>)result.get("dimensions");
        // Sleep averages 100 and 50 to 75; total (75+100+100+0)/4 = 68.75 rounds to 69.
        assertEquals(75,((Map<?,?>)dimensions.get(0)).get("score"));
        assertEquals(69,result.get("score"));
        assertEquals("建议调整",result.get("level"));
    }

    @Test void unknownAnswerCountsAsMissing(){
        var answers=fullAnswers();answers.put("s","选项C");
        var result=model.calculate(questions(),answers);
        assertNull(((Map<?,?>)((List<?>)result.get("dimensions")).get(0)).get("score"));
        assertNull(result.get("score"));
    }

    @Test void adviceOnlyListsDimensionsBelowEighty(){
        var result=model.calculate(questions(),fullAnswers());
        String advice=str(result,"advice");
        assertTrue(advice.contains("压力与恢复："));
        assertFalse(advice.contains("睡眠与作息："));
        assertFalse(advice.contains("活动与久坐："));
        assertFalse(advice.contains("饮食与规律："));
    }

    @Test void adviceFallsBackWhenAllDimensionsStable(){
        var answers=map("s","选项B","a","选项B","n","选项B","r","选项A");
        var result=model.calculate(questions(),answers);
        assertEquals(100,result.get("score"));
        assertEquals("习惯较稳定",result.get("level"));
        assertEquals("继续保持相对稳定的生活习惯，定期回顾自己的变化。",result.get("advice"));
    }

    @Test void validateRejectsNonSingleChoiceOrOptionalScoredQuestion(){
        var multiple=questions();multiple.get(0).put("type","多选");
        assertThrows(ApiException.class,()->model.validate(multiple));
        var optional=questions();optional.get(0).put("required",false);
        assertThrows(ApiException.class,()->model.validate(optional));
    }

    @Test void validateRejectsOutOfRangeScoresAndCountMismatch(){
        var negative=questions();negative.get(0).put("scoring",map("dimension","sleep","scores",List.of(-1,100)));
        assertThrows(ApiException.class,()->model.validate(negative));
        var over=questions();over.get(0).put("scoring",map("dimension","sleep","scores",List.of(0,101)));
        assertThrows(ApiException.class,()->model.validate(over));
        var fewer=questions();fewer.get(0).put("scoring",map("dimension","sleep","scores",List.of(100)));
        assertThrows(ApiException.class,()->model.validate(fewer));
        var unknownDimension=questions();unknownDimension.get(0).put("scoring",map("dimension","unknown","scores",List.of(0,100)));
        assertThrows(ApiException.class,()->model.validate(unknownDimension));
    }

    @Test void validateIgnoresQuestionsWithoutScoringConfig(){
        var questions=questions();
        questions.add(map("id","x","title","非评分题","type","简答","required",false,"options",List.of()));
        assertDoesNotThrow(()->model.validate(questions));
    }
}
