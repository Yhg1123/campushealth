// 【后端测试】【活动海报】校验展示日期、跳转目标、图片与个性化前的海报列表。
package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PosterServiceTest {
    private final Database db=mock(Database.class);
    private final PosterService service=new PosterService(db);
    private final Map<String,Object> body=map("title","体检季","sort",1,"theme","teal");

    @Test void displayIncludesBothEndpointDatesButHonorsDisabledFlag(){
        var row=map("enabled",true,"starts_on","2026-12-01","ends_on","2026-12-05");
        assertEquals("未开始",service.displayStatus(row,"2026-11-30"));
        assertEquals("展示中",service.displayStatus(row,"2026-12-01"));
        assertEquals("展示中",service.displayStatus(row,"2026-12-05"));
        assertEquals("已结束",service.displayStatus(row,"2026-12-06"));
        row.put("enabled",false);
        assertEquals("已停用",service.displayStatus(row,"2026-12-03"));
    }

    @Test void loginBannersHaveSeparatePublicImageLinksAndNoAdminMetadata(){
        var row=map("id","B","image_id","I","enabled",true,"version",3);
        when(db.list(contains("login_banners"),any(Object[].class))).thenReturn(List.of(row));
        var guest=service.loginList(false).getFirst();
        var admin=service.loginList(true).getFirst();
        assertEquals("/api/login-banners/images/I",guest.get("imageUrl"));
        assertEquals("/api/poster-images/I",admin.get("imageUrl"));
        assertFalse(guest.containsKey("version"));
        assertEquals(3,admin.get("version"));
    }

    @Test void targetedBookingResolvesHospitalAndExamTypeFromTheSelectedSlot(){
        when(db.one(contains("FROM exam_schedules"),eq("Z"))).thenReturn(map("hospital_id","H","type_id","T"));
        when(db.count(contains("FROM hospitals"),eq("H"))).thenReturn(1);
        when(db.count(contains("FROM exam_types"),eq("T"))).thenReturn(1);
        body.put("scheduleId","Z");
        var saved=service.values(body);
        assertEquals("H",saved.get("hospital_id"));
        assertEquals("T",saved.get("type_id"));
        body.put("hospitalId","other");
        assertThrows(ApiException.class,()->service.values(body));
    }

    @Test void invalidDatesAndIncompletePosterCannotBePublished(){
        body.put("startsOn","2026-02-30");
        assertThrows(ApiException.class,()->service.values(body));
        body.put("startsOn","2026-12-21");
        body.put("endsOn","2026-12-20");
        assertThrows(ApiException.class,()->service.values(body));
        body.remove("endsOn");
        body.put("presentation","poster");
        assertThrows(ApiException.class,()->service.values(body));
    }

    @Test void unavailableTargetsOnlyAppearInManagement(){
        var news=map("id","N","enabled",true,"kind","notice");
        var survey=map("id","S","enabled",true,"kind","survey","survey_status","已关闭");
        var booking=map("id","B","enabled",true,"kind","booking","hospital_id","H");
        when(db.list(contains("FROM homepage_banners"))).thenReturn(List.of(news,survey,booking));
        var admin=service.banners(true);
        assertEquals(List.of("展示中","问卷未开放","暂无开放排班"),
            admin.stream().map(b->b.view().get("displayStatus")).toList());
        assertEquals(List.of("N"),service.banners(false).stream().map(b->b.view().get("id")).toList());
    }
}
