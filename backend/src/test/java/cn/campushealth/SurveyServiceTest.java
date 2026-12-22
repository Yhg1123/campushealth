// 【后端测试】【健康问卷】校验问卷结构、版本、审核退回及历史评分依据。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SurveyServiceTest {
    private final Database db=spy(new Database(null,new ObjectMapper()));
    private final AuthService auth=mock(AuthService.class);
    private final WorkspaceService views=mock(WorkspaceService.class);
    private final RiskReviewService risks=mock(RiskReviewService.class);
    private final SurveyService service=new SurveyService(db,auth,views,null,null,risks);
    private final Actor doctor=new Actor("D","d","doctor","医生","H",false);
    private final Actor student=new Actor("S","s","student","学生","",false);

    private Map<String,Object> question(String id,String type){
        return map("id",id,"type",type,"title","  频率  ","required",true,"options",List.of("低","高"));
    }

    @Test void normalizedQuestionCodesAndChoicesRetainOrderWithoutMutatingInput(){
        var first=question(" q1 ","单选");
        first.put("options",List.of(" 低 ","中"," 高"));
        var clean=service.validateQuestions(List.of(first,question("q2","文本")));
        assertEquals("q1",clean.getFirst().get("id"));
        assertEquals("频率",clean.getFirst().get("title"));
        assertEquals(List.of("低","中","高"),clean.getFirst().get("options"));
        assertEquals(List.of(),clean.getLast().get("options"));
        assertEquals(" q1 ",first.get("id"));
    }

    @Test void invalidQuestionsReportBadInput(){
        var duplicate=question("q","多选");
        duplicate.put("options",List.of(" A","A "));
        for(Object invalid:new Object[]{null,List.of(),List.of(3),Collections.singletonList(null),
                List.of(map("id",1,"title","问题")),List.of(question("q","数值")),List.of(duplicate),
                List.of(question("q","单选"),question(" q ","文本")),Collections.nCopies(51,question("q","文本"))}){
            var failure=assertThrows(ApiException.class,()->service.validateQuestions(invalid));
            assertEquals(400,failure.status);
        }
    }

    @Test void answersMustMatchTheDisplayedVersion(){
        var fields=List.of(question("one","单选"),question("many","多选"),question("note","文本"));
        var input=map("one","低","many",List.of("低","高"),"note","  备注  ","old","旧题");
        assertEquals(map("one","低","many",List.of("低","高"),"note","备注"),service.answers(fields,input));
        for(var bad:map("one","旧选项","many",List.of("低","低"),"note","  ").entrySet()){
            var copy=new HashMap<>(input);
            copy.put(bad.getKey(),bad.getValue());
            assertThrows(ApiException.class,()->service.answers(fields,copy));
        }
        for(Object bad:List.of("高",List.of(),List.of("旧选项"))){
            input.put("many",bad);
            assertThrows(ApiException.class,()->service.answers(fields,input));
        }
    }

    @Test void aSubmissionFreezesVersionQuestionsAndAnswers(){
        doReturn(map("status","已发布","start_date",today().minusDays(1),"end_date",today().plusDays(1),
            "version",2,"reviewer_id","D","title","问卷")).when(db).one(contains("FROM questionnaires"),eq("Q"));
        doReturn(1).when(db).count(contains("FROM sys_users"),eq("D"));
        doReturn(0).when(db).count(contains("FROM submission_slots"),eq("S"),eq("Q"),eq(2));
        doNothing().when(db).insert(anyString(),anyMap());
        when(views.survey("Q")).thenReturn(map("questions",List.of(question("q","单选"))));
        var request=map("version",1,"answers",map("q","低"));
        assertThrows(ApiException.class,()->service.submit(student,"Q",request));
        verify(db,never()).insert(anyString(),anyMap());
        request.put("version",2);
        var saved=(Map<?,?>)service.submit(student,"Q",request);
        verify(db).insert(eq("questionnaire_submissions"),argThat(row->
            row.get("id").equals(saved.get("id"))&&row.get("version").equals(2)
            &&row.get("question_snapshot").toString().contains("频率")
            &&row.get("survey_snapshot").toString().contains("问卷")));
        verify(db).insert("questionnaire_answers",map("submission_id",saved.get("id"),"question_code","q","answer_json",db.encode("低")));
        verify(db).insert(eq("submission_slots"),argThat(row->"S".equals(row.get("student_id"))));
    }

    @Test void returnRequiresReviewerCommentAndReleasesSubmissionSlot(){
        doReturn(map("status","待审核","reviewer_id","D")).when(db).one(contains("FROM questionnaire_submissions"),eq("A"));
        doReturn(1).when(db).update(anyString(),any(Object[].class));
        var request=map("approve",false,"comment"," ");
        assertThrows(ApiException.class,()->service.review(doctor,"A",request));
        request.put("comment","请补全");
        service.review(doctor,"A",request);
        verify(db).update(contains("DELETE FROM submission_slots"),eq("A"));
        verify(db).update(contains("UPDATE questionnaire_submissions"),eq("已退回"),eq("请补全"),any(),eq("A"));
        verifyNoInteractions(risks);
    }

    @ParameterizedTest
    @CsvSource({"高,100,习惯较稳定","低,50,持续关注","旧选项,,资料待补充"})
    void legacyScoresComeFromFrozenOptions(String answer,Integer score,String level){
        doNothing().when(db).insert(anyString(),anyMap());
        when(risks.activeRule("风险提示")).thenReturn(null);
        when(risks.activeRule("评级规则")).thenReturn(map("scoringMethod","option-index-v1","name","基础","version",1));
        var submission=map("id","A","studentId","S","surveySnapshot",map("title","生活习惯"),
            "questionSnapshot",List.of(question("q1","单选"),question("q2","单选")),
            "answers",map("q1","高","q2",answer));
        var id=service.assess(doctor,submission);
        verify(db).insert(eq("health_assessments"),argThat(row->id.equals(row.get("id"))
            &&Objects.equals(score,row.get("score"))&&level.equals(row.get("level"))));
        verify(db,never()).insert(eq("risk_predictions"),anyMap());
    }
}
