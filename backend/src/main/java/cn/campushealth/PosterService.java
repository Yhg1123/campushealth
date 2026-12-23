// 【后端】【活动海报】校验海报内容、投放时段和展示状态，生成登录页及工作台列表。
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
    // 登录页未建立会话，文案和图片必须遵守同一个公开展示条件。
    private static final String LIVE_LOGIN = "enabled=TRUE AND (starts_on IS NULL OR starts_on<=?) AND (ends_on IS NULL OR ends_on>=?)";
    boolean publicImage(String id){
        String day=today().toString();
        return db.count("SELECT COUNT(*) FROM login_banners WHERE image_id=? AND "+LIVE_LOGIN,id,day,day)>0;
    }

    Map<String,Object> loginValues(Map<String,Object> body){
        String theme=text(body,"theme",16);
        require(Set.of("running","teal","blue").contains(theme),"请选择登录页背景。");
        String image=optionalText(body,"imageId",48);
        require(image.isEmpty()||db.count("SELECT COUNT(*) FROM poster_images WHERE id=?",image)==1,"海报图片不存在，请重新上传。");
        String start=date(body,"startsOn"),end=date(body,"endsOn");
        require(start==null||end==null||start.compareTo(end)<=0,"展示结束日期不能早于开始日期。");
        return map("label",optionalText(body,"label",18),"title",text(body,"title",12),
            "second_line",optionalText(body,"secondLine",12),"subtitle",optionalText(body,"subtitle",70),
            "theme",theme,"image_id",nullable(image),"sort_order",integer(body,"sort",1,20),
            "enabled",!body.containsKey("enabled")||bool(body.get("enabled")),"starts_on",start,"ends_on",end);
    }

    String displayStatus(Map<String,Object> row,String day){
        String start=str(row,"starts_on"),end=str(row,"ends_on");
        if(!bool(row.get("enabled")))return "已停用";
        if(!start.isEmpty()&&start.compareTo(day)>0)return "未开始";
        if(!end.isEmpty()&&end.compareTo(day)<0)return "已结束";
        return "展示中";
    }

    public List<Map<String,Object>> loginList(boolean admin){
        String day=today().toString();
        var rows=admin?db.list("SELECT * FROM login_banners ORDER BY sort_order,id")
            :db.list("SELECT id,label,title,second_line,subtitle,theme,image_id FROM login_banners WHERE "+LIVE_LOGIN+" ORDER BY sort_order,id",day,day);
        var result=new ArrayList<Map<String,Object>>();
        for(var row:rows){
            String image=str(row,"image_id");
            var item=map("id",row.get("id"),"label",row.get("label"),"title",row.get("title"),
                "secondLine",row.get("second_line"),"subtitle",row.get("subtitle"),"theme",row.get("theme"),
                "imageUrl",image.isEmpty()?"":(admin?"/api/poster-images/":"/api/login-banners/images/")+image);
            if(admin)item.putAll(map("imageId",image,"sort",row.get("sort_order"),"version",row.get("version"),
                "enabled",bool(row.get("enabled")),"startsOn",str(row,"starts_on"),"endsOn",str(row,"ends_on"),
                "displayStatus",displayStatus(row,day)));
            result.add(item);
        }
        return result;
    }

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
    // 【后端】【活动海报】只合并海报本身的展示条件，答卷编号和操作按钮按当前学生单独计算。
    record Banner(Map<String,Object> view,Object surveyVersion) {}

    List<Banner> banners(boolean admin){
        String day=today().toString(),time=java.time.LocalTime.now(ZONE).toString().substring(0,5);
        var rows=db.list("SELECT b.*,h.name AS hospital_name,t.name AS type_name,q.title AS survey_title,q.status AS survey_status,q.start_date AS survey_start,q.end_date AS survey_end,q.version AS survey_version FROM homepage_banners b LEFT JOIN hospitals h ON h.id=b.hospital_id LEFT JOIN exam_types t ON t.id=b.type_id LEFT JOIN questionnaires q ON q.id=b.questionnaire_id ORDER BY b.sort_order,b.id");
        var result=new ArrayList<Banner>();
        for(var row:rows){
            String kind=str(row,"kind"),start=str(row,"starts_on"),end=str(row,"ends_on"),hospital=str(row,"hospital_id"),type=str(row,"type_id"),schedule=str(row,"schedule_id"),survey=str(row,"questionnaire_id");
            String status=displayStatus(row,day);
            boolean available=true;String target="",deadline=end;
            if(kind.equals("survey")){
                available="已发布".equals(str(row,"survey_status"))&&str(row,"survey_start").compareTo(day)<=0&&str(row,"survey_end").compareTo(day)>=0;
                target=str(row,"survey_title");String surveyEnd=str(row,"survey_end");if(deadline.isEmpty()||surveyEnd.compareTo(deadline)<0)deadline=surveyEnd;
            }else if(kind.equals("booking")){
                target=(hospital.isEmpty()?"全部校内科室":str(row,"hospital_name"))+(type.isEmpty()?"":" · "+str(row,"type_name"));
                if(!hospital.isEmpty()||!type.isEmpty()||!schedule.isEmpty())available=db.count("SELECT COUNT(*) FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id JOIN exam_types t ON t.id=s.type_id JOIN sys_users d ON d.id=s.doctor_id WHERE s.status='开放' AND h.enabled=TRUE AND h.service_kind='campus' AND t.enabled=TRUE AND d.enabled=TRUE AND d.role='doctor' AND d.hospital_id=s.hospital_id AND (s.exam_date>? OR (s.exam_date=? AND s.end_time>?)) AND (?='' OR s.hospital_id=?) AND (?='' OR s.type_id=?) AND (?='' OR s.id=?)",day,day,time,hospital,hospital,type,type,schedule,schedule)>0;
            }else target="活动公告";
            if(status.equals("展示中")&&!available)status=kind.equals("survey")?"问卷未开放":"暂无开放排班";
            if(!admin&&!status.equals("展示中"))continue;
            String button=str(row,"button_text");if(button.isEmpty())button=kind.equals("survey")?"立即填写问卷":kind.equals("notice")?"查看公告":"预约我的体检";
            result.add(new Banner(map("id",row.get("id"),"version",row.get("version"),"title",row.get("title"),"subtitle",row.get("subtitle"),"theme",row.get("theme"),"sort",row.get("sort_order"),"enabled",bool(row.get("enabled")),"kind",kind,"presentation",row.get("presentation"),"content",str(row,"content"),"buttonText",str(row,"button_text"),"actionText",button,"imageId",str(row,"image_id"),"imageUrl",str(row,"image_id").isEmpty()?"":"/api/poster-images/"+row.get("image_id"),"startsOn",start,"endsOn",end,"hospitalId",hospital,"typeId",type,"scheduleId",schedule,"surveyId",survey,"hideCompleted",bool(row.get("hide_completed")),"displayStatus",status,"targetLabel",target,"deadline",deadline,"submissionId",""),row.get("survey_version")));
        }return result;
    }

    // 【后端】 【活动海报】用学生的答卷状态判断是否隐藏已完成的活动。
    static List<Map<String,Object>> forStudent(List<Banner> banners,List<Map<String,Object>> submissions){
        var visible=new ArrayList<Map<String,Object>>();
        for(var banner:banners){
            var view=banner.view();
            var own="survey".equals(view.get("kind"))?submissions.stream()
                .filter(s->!bool(s.get("isSimulated"))&&Set.of("待审核","已通过").contains(s.get("status")))
                .filter(s->Objects.equals(view.get("surveyId"),s.get("surveyId"))&&Objects.equals(banner.surveyVersion(),s.get("version")))
                .findFirst().orElse(null):null;
            if(own==null)visible.add(view);
            else if(!bool(view.get("hideCompleted"))){
                var copy=new LinkedHashMap<>(view);
                copy.put("actionText","查看我的回答");
                copy.put("submissionId",own.get("id"));
                visible.add(copy);
            }
        }
        return visible;
    }
}
