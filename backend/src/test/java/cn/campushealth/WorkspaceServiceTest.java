// 【后端测试】【工作台】验证公共目录和个人答卷、海报按钮及病史的边界。
package cn.campushealth;

import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkspaceServiceTest {
    private final Database db=mock(Database.class);
    private final DoctorAttendance attendance=mock(DoctorAttendance.class);
    private final PosterService posters=mock(PosterService.class);
    private final WorkspaceService views=spy(new WorkspaceService(db,null,attendance,posters));
    private final Actor student=new Actor("S","s","student","学生","",false);

    @Test void completedOrFailedReadsCannotServeTheNextRefresh(){
        var reads=new ConcurrentRead<String>();
        assertEquals("剩余 1",reads.read(()->"剩余 1"));
        assertEquals("剩余 0",reads.read(()->"剩余 0"));
        assertThrows(IllegalStateException.class,()->reads.read(()->{throw new IllegalStateException();}));
        assertEquals("已关闭",reads.read(()->"已关闭"));
    }

    @Test void onlyPersonalProfileContainsPrivateHealthContext(){
        var row=map("user_id","S","gender","未填写","medical_history","记录","share_risk_history",true);
        when(db.one(contains("student_profiles"),eq("S"))).thenReturn(row);
        assertEquals("记录",views.profile("S",true).get("medicalHistory"));
        assertEquals(true,views.profile("S",true).get("shareRiskHistory"));
        var limited=views.profile("S",false);
        assertFalse(limited.containsKey("shareRiskHistory"));
        assertFalse(limited.containsKey("medicalHistory"));
        assertFalse(limited.containsKey("currentConcern"));
        assertEquals(403,assertThrows(ApiException.class,()->views.requireStudentAccess(student,"other")).status);
        views.requireStudentAccess(student,"S");
    }

    @Test void completedSurveyCanBeHiddenOrLinkToOnlyTheCurrentStudentsAnswer(){
        var base=map("kind","survey","surveyId","Q","hideCompleted",false,"submissionId","","actionText","填写");
        var banner=new PosterService.Banner(base,2);
        var hidden=new PosterService.Banner(map("kind","survey","surveyId","Q","hideCompleted",true),2);
        var common=List.of(banner,hidden);
        var answer=map("id","A","surveyId","Q","version",2,"status","待审核","isSimulated",false);
        var own=PosterService.forStudent(common,List.of(answer));
        assertEquals(1,own.size());
        assertEquals("A",own.getFirst().get("submissionId"));
        assertEquals("查看我的回答",own.getFirst().get("actionText"));
        var other=PosterService.forStudent(common,List.of());
        assertEquals(2,other.size());
        assertEquals("",other.getFirst().get("submissionId"));
        assertEquals("填写",base.get("actionText"));
        for(var pair:map("version",1,"status","已退回","isSimulated",true).entrySet()){
            var ignored=new HashMap<>(answer);
            ignored.put(pair.getKey(),pair.getValue());
            assertEquals(other,PosterService.forStudent(common,List.of(ignored)));
        }
    }

    @Test void archivedSurveysRemainVisibleOnlyToTheirSubmitters(){
        var other=new Actor("S2","s2","student","学生二","",false);
        when(db.one(contains("AS hasSubmissions"),eq("S"))).thenReturn(map("hasSubmissions",1));
        when(db.one(contains("AS hasSubmissions"),eq("S2"))).thenReturn(map("hasSubmissions",0));
        doReturn(List.of()).when(views).rows(anyString(),any(Object[].class));
        doReturn(List.of(map("id","A","surveyId","closed"))).when(views).submissions("WHERE student_id=?","S");
        var published=List.of(map("id","open"));
        var all=List.of(map("id","open"),map("id","closed"));
        doReturn(all).when(views).surveys(contains("questionnaire_submissions"),eq("S"));
        var catalog=new WorkspaceService.StudentCatalog(LocalDateTime.now(ZONE),map("schedules",List.of()),published,List.of());
        var home=views.workspace(student,catalog);
        var another=views.workspace(other,catalog);
        assertEquals(all,home.get("surveys"));
        assertEquals(published,another.get("surveys"));
        assertEquals(List.of(),another.get("submissions"));
        assertEquals(List.of("S2"),another.get("authorizedStudentIds"));
        assertEquals("S2",((Map<?,?>)another.get("currentUser")).get("id"));
        verify(views,never()).surveys(anyString(),eq("S2"));
        verify(views,never()).submissions("WHERE student_id=?","S2");
    }

    @Test void emptySectionsSkipQueriesAndNextRefreshSeesNewRecords(){
        var catalog=new WorkspaceService.StudentCatalog(LocalDateTime.now(ZONE),map(),List.of(),List.of());
        when(db.one(contains("AS hasRecords"),eq("S"))).thenReturn(
            map("user_id","S","hasRecords",0),map("user_id","S","hasRecords",1));
        doReturn(List.of()).when(views).rows(anyString(),any(Object[].class));
        var records=List.of(map("studentId","S","id","R"));
        doReturn(records).when(views).rows(contains("FROM health_records"),eq("S"));
        var first=views.workspace(student,catalog);
        for(String key:List.of("healthFollowups","appointments","consultations","records",
                               "submissions","assessments","riskReviews","referrals")){
            assertEquals(List.of(),first.get(key),key);
        }
        assertFalse(((Map<?,?>)first.get("profile")).containsKey("hasRecords"));
        verify(views,never()).rows(contains("FROM health_records"),eq("S"));
        assertEquals(records,views.workspace(student,catalog).get("records"));
        verify(views,times(1)).rows(contains("FROM health_records"),eq("S"));
        verify(views,never()).consultations(eq(student),anyString(),any(Object[].class));
    }

    @Test void catalogGroupsTeamMembersWithoutAnyIndividualStudentRecords(){
        doReturn(List.of()).when(views).rows(anyString(),any(Object[].class));
        doReturn(List.of(map("id","one","teamName","一组"),map("id","two","teamName","")))
            .when(views).rows(contains("FROM exam_schedules"));
        when(db.list(contains("FROM exam_schedule_members"))).thenReturn(List.of(
            map("scheduleId","one","doctorId","D","items_json","items")));
        when(db.decode("items")).thenReturn(List.of("height"));
        var catalog=views.studentCatalog();
        assertEquals(Set.of("hospitals","examTypes","schedules","doctorAvailability"),catalog.directory().keySet());
        var slots=(List<?>)catalog.directory().get("schedules");
        var team=(Map<?,?>)((Map<?,?>)slots.getFirst()).get("team");
        assertEquals("一组",team.get("name"));
        assertEquals(1,((List<?>)team.get("members")).size());
        assertNull(((Map<?,?>)slots.getLast()).get("team"));
        verify(views).surveys("WHERE status='已发布'");
        verify(posters).banners(false);
    }
}
