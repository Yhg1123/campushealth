// 【后端测试】【风险复核】单测核对相邻测量比较、年龄边界与问卷依据的来源。
package cn.campushealth;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.map;
import static org.junit.jupiter.api.Assertions.*;

class RiskEvidenceTest {
    private RiskEvidence.Exam exam(int day,Map<String,Object> values) {
        return new RiskEvidence.Exam("A"+day,LocalDate.of(2026,10,day),"体检",values,List.of(),false);
    }
    private List<?> alerts(Map<String,Object> values,String birth) {
        return (List<?>)RiskEvidence.collect(List.of(exam(1,values)),birth,"无",null,List.of()).get("alerts");
    }
    @Test void adultThresholdsAreInclusiveAndUnknownAgeDoesNotQualify() {
        var v=map("height",200,"weight",96,"systolic",140,"diastolic",80);
        assertEquals(2,alerts(v,"2008-10-01").size());
        assertTrue(alerts(v,"2008-10-02").isEmpty());
        assertTrue(alerts(v,"").isEmpty());
        assertTrue(alerts(v,"未登记").isEmpty());
        v.put("systolic",139);
        v.put("diastolic",90);
        v.put("weight",74);
        assertEquals(1,alerts(v,"2000-01-01").size());
        v.put("diastolic",89);
        assertTrue(alerts(v,"2000-01-01").isEmpty());
        v.put("weight",73.99);
        assertEquals(1,alerts(v,"2000-01-01").size());
    }
    @Test void sparseReportsCompareOnlyLikeMeasurements() {
        var exams=List.of(exam(4,map("height",165)),exam(3,map()),exam(2,map("weight",50.1)),exam(1,map("weight",52.45)));
        var result=RiskEvidence.collect(exams,"","",null,List.of());
        var metrics=(List<?>)result.get("metrics");
        assertEquals(2,metrics.size());
        assertNull(((Map<?,?>)metrics.getFirst()).get("delta"));
        assertEquals("-2.35",((Map<?,?>)metrics.getLast()).get("delta").toString());
        assertFalse(metrics.toString().contains("体质指数"));
    }
    @Test void onlyExplicitExamFlagsAndScoredDimensionsAddReviewItems() {
        var report=new RiskEvidence.Exam("B",LocalDate.now(),"专科",map(),
            List.of(map("label","内科","value","未见异常"),map("label","口腔科","value","需复查")),true);
        var result=RiskEvidence.collect(List.of(report),"","待核对的用药情况",map("score",75),
            List.of(map("label","活动","score",59), map("label","睡眠","score",60)));
        var alerts=(List<?>)result.get("alerts");
        assertEquals(4,alerts.size());
        assertFalse(alerts.toString().contains("内科"));
        assertFalse(alerts.toString().contains("睡眠"));
        assertTrue(alerts.getLast().toString().contains("关联"));
    }
}
