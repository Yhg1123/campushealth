// 【后端测试】【体检登记】单测区分单项检查与整套体检，验证待补报告和不合理的测量组合。
package cn.campushealth;

import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;

class ExamMeasurementsTest {
    @Test void specialtyReportIncludesOnlyActualFindings() {
        var date=today().toString();
        var request=map("date",date,"visionLeft","5.0","summary","单项记录");
        var metrics=ExamMeasurements.metrics(ExamMeasurements.collect(request,"CAT_E_VISION",date,true));
        assertFalse(metrics.containsKey("height"));
        assertFalse(metrics.containsKey("systolic"));
        assertTrue(metrics.get("findings").toString().contains("左眼裸眼视力"));
        assertThrows(ApiException.class,()->ExamMeasurements.collect(request,"E002",date,true));
        request.remove("visionLeft");
        assertThrows(ApiException.class,()->ExamMeasurements.collect(request,"CAT_E_VISION",date,true));
    }

    @Test void unfinishedExamsCanOnlyBeSavedAsDrafts() {
        String date=today().toString();
        var request=map("date",date,"oral","已登记","blood","待出报告","summary","单项记录");
        assertEquals("待出报告",ExamMeasurements.collect(request,"CAT_E_ORAL",date,false).get("blood"));
        assertThrows(ApiException.class,()->ExamMeasurements.collect(request,"CAT_E_ORAL",date,true));
        request.remove("blood");
        request.put("systolic","110");
        assertThrows(ApiException.class,()->ExamMeasurements.collect(request,"CAT_E_ORAL",date,true));
        request.put("diastolic","120");
        assertThrows(ApiException.class,()->ExamMeasurements.collect(request,"CAT_E_ORAL",date,true));
    }
}
