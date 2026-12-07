package cn.campushealth;

import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@Service
public class PosterService {
    final Database db;
    public PosterService(Database db){this.db=db;}
    String optionalText(Map<String,Object> body,String key,int max){String value=str(body,key).trim();require(value.length()<=max,"海报字段内容过长："+key);return value;}
    String date(Map<String,Object> body,String key){String value=optionalText(body,key,10);if(value.isEmpty())return null;try{return LocalDate.parse(value).toString();}catch(Exception e){throw new ApiException(400,"请选择有效的展示日期。");}}
    Object nullable(String value){return value.isEmpty()?null:value;}
    Map<String,Object> values(Map<String,Object> body){
        String kind=str(body,"kind");if(kind.isEmpty())kind="booking";
        String theme=text(body,"theme",16),presentation=str(body,"presentation");if(presentation.isEmpty())presentation="cover";
        require(Set.of("teal","blue").contains(theme)&&Set.of("cover","poster").contains(presentation),"请选择有效的海报样式。");
        require(Set.of("booking","survey","notice").contains(kind),"活动分类无效。");
        String start=date(body,"startsOn"),end=date(body,"endsOn");require(start==null||end==null||start.compareTo(end)<=0,"展示结束日期不能早于开始日期。");
        String image=optionalText(body,"imageId",48),hospital=optionalText(body,"hospitalId",48),type=optionalText(body,"typeId",48),schedule=optionalText(body,"scheduleId",48),survey=optionalText(body,"surveyId",48);
        require(image.isEmpty()||db.count("SELECT COUNT(*) FROM poster_images WHERE id=?",image)==1,"海报图片不存在，请重新上传。");
        require(!presentation.equals("poster")||!image.isEmpty(),"完整海报样式需要上传一张图片。");
        if(kind.equals("booking")){
            survey="";
            if(!schedule.isEmpty()){
                var slot=db.one("SELECT hospital_id,type_id FROM exam_schedules WHERE id=?",schedule);
                require((hospital.isEmpty()||hospital.equals(str(slot,"hospital_id")))&&(type.isEmpty()||type.equals(str(slot,"type_id"))),"排班与选择的科室、体检类型不一致。");hospital=str(slot,"hospital_id");type=str(slot,"type_id");
            }
            require(hospital.isEmpty()||db.count("SELECT COUNT(*) FROM hospitals WHERE id=? AND enabled=TRUE AND service_kind='campus'",hospital)==1,"请选择启用的校内科室。");
            require(type.isEmpty()||db.count("SELECT COUNT(*) FROM exam_types WHERE id=? AND enabled=TRUE",type)==1,"请选择启用的体检类型。");
        }else{hospital="";type="";schedule="";if(kind.equals("survey"))require(!survey.isEmpty()&&db.count("SELECT COUNT(*) FROM questionnaires WHERE id=? AND status='已发布'",survey)==1,"请关联一份已发布的问卷。");else survey="";}
        return map("title",text(body,"title",160),"subtitle",optionalText(body,"subtitle",300),"theme",theme,"sort_order",integer(body,"sort",1,20),"enabled",!body.containsKey("enabled")||bool(body.get("enabled")),"kind",kind,"presentation",presentation,"image_id",nullable(image),"content",optionalText(body,"content",5000),"button_text",optionalText(body,"buttonText",30),"starts_on",start,"ends_on",end,"hospital_id",nullable(hospital),"type_id",nullable(type),"schedule_id",nullable(schedule),"questionnaire_id",nullable(survey),"hide_completed",!body.containsKey("hideCompleted")||bool(body.get("hideCompleted")));
    }
    public List<Map<String,Object>> list(Actor actor){
        boolean admin=actor.role().equals("admin");String day=today().toString(),time=java.time.LocalTime.now(ZONE).toString().substring(0,5);
        var rows=db.list("SELECT b.*,h.name AS hospital_name,t.name AS type_name,q.title AS survey_title,q.status AS survey_status,q.start_date AS survey_start,q.end_date AS survey_end,q.version AS survey_version FROM homepage_banners b LEFT JOIN hospitals h ON h.id=b.hospital_id LEFT JOIN exam_types t ON t.id=b.type_id LEFT JOIN questionnaires q ON q.id=b.questionnaire_id ORDER BY b.sort_order,b.id");
        var submitted=actor.role().equals("student")?db.list("SELECT id,questionnaire_id,version FROM questionnaire_submissions WHERE student_id=? AND is_simulated=FALSE AND status IN ('待审核','已通过') ORDER BY submitted_at DESC",actor.id()):List.<Map<String,Object>>of();
        var result=new ArrayList<Map<String,Object>>();
        for(var row:rows){
            String kind=str(row,"kind"),start=str(row,"starts_on"),end=str(row,"ends_on"),hospital=str(row,"hospital_id"),type=str(row,"type_id"),schedule=str(row,"schedule_id"),survey=str(row,"questionnaire_id");
            String status=!bool(row.get("enabled"))?"已停用":!start.isEmpty()&&start.compareTo(day)>0?"未开始":!end.isEmpty()&&end.compareTo(day)<0?"已结束":"展示中";
            boolean available=true;String target="",deadline=end;Map<String,Object> own=null;
            if(kind.equals("survey")){
                available="已发布".equals(str(row,"survey_status"))&&str(row,"survey_start").compareTo(day)<=0&&str(row,"survey_end").compareTo(day)>=0;
                target=str(row,"survey_title");String surveyEnd=str(row,"survey_end");if(deadline.isEmpty()||surveyEnd.compareTo(deadline)<0)deadline=surveyEnd;
                own=submitted.stream().filter(s->survey.equals(str(s,"questionnaire_id"))&&Objects.equals(row.get("survey_version"),s.get("version"))).findFirst().orElse(null);
            }else if(kind.equals("booking")){
                target=(hospital.isEmpty()?"全部校内科室":str(row,"hospital_name"))+(type.isEmpty()?"":" · "+str(row,"type_name"));
                if(!hospital.isEmpty()||!type.isEmpty()||!schedule.isEmpty())available=db.count("SELECT COUNT(*) FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id JOIN exam_types t ON t.id=s.type_id JOIN sys_users d ON d.id=s.doctor_id WHERE s.status='开放' AND h.enabled=TRUE AND h.service_kind='campus' AND t.enabled=TRUE AND d.enabled=TRUE AND d.role='doctor' AND d.hospital_id=s.hospital_id AND (s.exam_date>? OR (s.exam_date=? AND s.end_time>?)) AND (?='' OR s.hospital_id=?) AND (?='' OR s.type_id=?) AND (?='' OR s.id=?)",day,day,time,hospital,hospital,type,type,schedule,schedule)>0;
            }else target="活动公告";
            if(status.equals("展示中")&&!available)status=kind.equals("survey")?"问卷未开放":"暂无开放排班";
            if(!admin&&(!status.equals("展示中")||own!=null&&bool(row.get("hide_completed"))))continue;
            String button=own!=null?"查看我的回答":str(row,"button_text");if(button.isEmpty())button=kind.equals("survey")?"立即填写问卷":kind.equals("notice")?"查看公告":"预约我的体检";
            result.add(map("id",row.get("id"),"version",row.get("version"),"title",row.get("title"),"subtitle",row.get("subtitle"),"theme",row.get("theme"),"sort",row.get("sort_order"),"enabled",bool(row.get("enabled")),"kind",kind,"presentation",row.get("presentation"),"content",str(row,"content"),"buttonText",str(row,"button_text"),"actionText",button,"imageId",str(row,"image_id"),"imageUrl",str(row,"image_id").isEmpty()?"":"/api/poster-images/"+row.get("image_id"),"startsOn",start,"endsOn",end,"hospitalId",hospital,"typeId",type,"scheduleId",schedule,"surveyId",survey,"hideCompleted",bool(row.get("hide_completed")),"displayStatus",status,"targetLabel",target,"deadline",deadline,"submissionId",own==null?"":own.get("id")));
        }return result;
    }
}
