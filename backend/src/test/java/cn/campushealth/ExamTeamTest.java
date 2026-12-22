// 【后端测试】【体检分工】单测覆盖组长、项目归属、草稿可见范围和多人签署条件。
package cn.campushealth;

import java.util.List;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;

class ExamTeamTest {
    private final Database db=new Database(null,null);

    @Test void assignmentsAreCanonicalAndIncludeTheLead(){
        var first=map("doctorId","a","items",List.of("weight","height"));
        var second=map("doctorId","b","items",List.of("oral"));
        var team=map("name"," 入学一组 ","members",List.of(second,first));
        var plan=ExamTeam.parse(db,team,"a");
        assertEquals("入学一组",plan.name());
        assertEquals(List.of("height","weight"),plan.assignments().get("a"));
        assertThrows(ApiException.class,()->ExamTeam.parse(db,team,"missing"));
        assertTrue(ExamTeam.parse(db,null,"a").assignments().isEmpty());
    }

    @Test void enrollmentTeamCanSplitAllFourCategoriesWithoutDroppingItems(){
        var groups=ExamMeasurements.ITEMS.stream().collect(java.util.stream.Collectors.groupingBy(ExamMeasurements.Item::group));
        var members=groups.entrySet().stream().map(g->map("doctorId",g.getKey(),
            "items",g.getValue().stream().map(ExamMeasurements.Item::key).toList())).toList();
        var plan=ExamTeam.parse(db,map("name","新生体检组","members",members),"基础测量");
        assertEquals(4,plan.assignments().size());
        assertEquals(ExamMeasurements.ITEMS.size(),plan.assignments().values().stream().mapToInt(List::size).sum());
        assertTrue(plan.assignments().get("视力与辨色").contains("visionLeft"));
        assertTrue(plan.assignments().get("检验与影像").contains("blood"));
    }

    @Test void eachItemHasOneOwnerAndBloodPressureCannotBeSplit(){
        var a=map("doctorId","a","items",List.of("height","weight"));
        var b=map("doctorId","b","items",List.of("height"));
        var team=map("name","一组","members",List.of(a,b));
        assertThrows(ApiException.class,()->ExamTeam.parse(db,team,"a"));
        a.put("items",List.of("systolic"));
        b.put("items",List.of("diastolic"));
        assertThrows(ApiException.class,()->ExamTeam.parse(db,team,"a"));
    }

    @Test void partialDraftIsPrivateAndSignoffRequiresEveryAssignedItem(){
        var date=today().toString();
        var keys=List.of("visionLeft","visionRight");
        var data=map("date",date,"visionLeft","5.0");
        assertTrue(ExamMeasurements.collect(data,date,false,keys,keys).containsKey("visionLeft"));
        assertThrows(ApiException.class,()->ExamMeasurements.collect(data,date,true,keys,keys));
        data.put("visionRight","4.9");
        assertEquals("4.9",ExamMeasurements.collect(data,date,true,keys,keys).get("visionRight"));
        data.put("height",175);
        assertThrows(ApiException.class,()->ExamMeasurements.collect(data,date,false,keys,keys));
        assertThrows(ApiException.class,()->ExamMeasurements.collect(data,date,true,keys,keys));
    }
}
