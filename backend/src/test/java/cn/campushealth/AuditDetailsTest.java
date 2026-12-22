// 【后端测试】【操作日志】单测核对账号变更字段、提交摘要与历史记录显示。
package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.map;
import static org.junit.jupiter.api.Assertions.*;

class AuditDetailsTest {
    @Test void legacyRecordsUseBusinessLabelsAndNeverShowOpaqueKeys(){
        var login=map("action","登录系统","target","some-old-user");
        var update=map("action","更新users","target","some-old-user");
        var poster=map("action","生成校园公告海报（未启用）","target","old-poster");
        var unknown=map("action","历史操作","target","no-longer-present");
        var missing=map("action","通过问卷审核","target","old-submission");
        var logs=List.of(login,update,poster,unknown,missing);
        AuditDetails.describe(logs,map(
            "users",List.of(map("id","some-old-user","name","测试医生","role","医生")),
            "banners",List.of(map("id","old-poster","title","体检准备"))));
        assertTrue(login.get("detail").toString().contains("医生"));
        assertEquals("更新账号",update.get("action"));
        assertEquals("账号「测试医生」",update.get("detail"));
        assertEquals("创建校园公告《体检准备》，暂未展示",poster.get("detail"));
        assertEquals("未保留更多操作信息",unknown.get("detail"));
        for(var event:logs)assertFalse(event.get("detail").toString().contains(event.get("target").toString()));
    }

    @Test void storedSummaryAndSubmittedVersionTakePriority(){
        var event=map("action","更新banners","target","b","detail","《原海报》 · 标题已更新");
        var answer=map("action","提交健康问卷","target","s");
        var consult=map("action","发送问诊回复","target","c");
        AuditDetails.describe(List.of(event,answer,consult),map(
            "banners",List.of(map("id","b","title","已改名")),
            "submissions",List.of(map("id","s","surveySnapshot",map("title","旧问卷","version",2),"answers","不得显示")),
            "consultations",List.of(map("id","c","subject","不得显示","description","不得显示","createdAt","2026-12-15 12:00"))));
        assertEquals("《原海报》 · 标题已更新",event.get("detail"));
        assertEquals("提交《旧问卷》第 2 版的答卷",answer.get("detail"));
        assertEquals("2026-12-15 12:00 发起的问诊 · 发送一条消息",consult.get("detail"));
    }

    @Test void accountChangesShowFieldNamesOnly(){
        var before=map("name","示例","role","doctor","enabled",1,"phone","旧值");
        var after=map("name","示例","role","doctor","enabled",true,"phone","新值","password_hash","私密数据");
        assertEquals("医生账号「示例」 · 联系方式已更新",AuditDetails.adminChange("users",after,before));
    }
}
