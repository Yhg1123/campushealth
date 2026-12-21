package cn.campushealth;

import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Component @Order(200)
public class CampusServiceExamples implements ApplicationRunner {
    private final AppointmentNumbers numbers;
    final Database db;final AuthService auth;final CheckupGuide guides;final ReferralService referrals;
    public CampusServiceExamples(Database db,AppointmentNumbers numbers,AuthService auth,CheckupGuide guides,ReferralService referrals){this.db=db;this.numbers=numbers;this.auth=auth;this.guides=guides;this.referrals=referrals;}
    @Override @Transactional public void run(ApplicationArguments args){
        String key="campus-service-examples-v1";if(db.count("SELECT COUNT(*) FROM data_packages WHERE package_key=?",key)>0)return;
        var doctor=db.optional("SELECT * FROM sys_users WHERE role='doctor' AND enabled=TRUE AND hospital_id='H001' ORDER BY CASE WHEN id='S001' THEN 0 ELSE 1 END,id LIMIT 1");if(doctor==null)return;
        String doctorId=str(doctor,"id");var days=new ArrayList<LocalDate>();LocalDate cursor=today();while(days.size()<3){cursor=cursor.plusDays(1);if(cursor.getDayOfWeek()!=DayOfWeek.SATURDAY&&cursor.getDayOfWeek()!=DayOfWeek.SUNDAY)days.add(cursor);}
        for(int day=0;day<days.size();day++)for(int part=0;part<2;part++){
            String from=part==0?"08:30":"14:00",to=part==0?"11:30":"16:30";
            if(db.count("SELECT COUNT(*) FROM exam_schedules WHERE hospital_id='H001' AND type_id='E001' AND exam_date=? AND start_time=? AND end_time=?",days.get(day).toString(),from,to)>0)continue;
            db.insert("exam_schedules",map("id","CS_DEMO_"+day+"_"+part,"hospital_id","H001","type_id","E001","exam_date",days.get(day).toString(),"start_time",from,"end_time",to,"capacity",20,"reserved",0,"status","开放","doctor_id",doctorId,"checkin_location","校医院前台，具体检查地点按现场指引","notes","课程示例排班；请以管理员确认后的体检指引为准。"));
        }
        for(int member=1;member<=6;member++){
            String student="S00"+member;if(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student' AND enabled=TRUE",student)==0)continue;
            String consultation="CCASE_"+student;LocalDate day=today().minusDays(member+1L);
            db.insert("consultations",map("id",consultation,"student_id",student,"doctor_id",doctorId,"subject","课程模拟 · 校园健康服务与生活安排咨询","description","模拟沟通资料，用于展示问诊、归档和转诊信息的关联，不代表本人实际健康情况。","status","已结束","created_at",Timestamp.valueOf(day.atTime(10,0)),"is_simulated",true));
            db.insert("consultation_messages",map("consultation_id",consultation,"sender_id",student,"sender_role","student","content","课程模拟：希望了解校园健康服务入口，以及如何合理安排作息与活动。","sent_at",Timestamp.valueOf(day.atTime(10,0))));
            db.insert("consultation_messages",map("consultation_id",consultation,"sender_id",doctorId,"sender_role","doctor","content","模拟回复：可结合自己的安排填写健康问卷，按需预约校内服务；持续不适时由专业人员进一步了解。","sent_at",Timestamp.valueOf(day.atTime(10,20))));
            db.insert("clinical_notes",map("consultation_id",consultation,"doctor_id",doctorId,"summary","系统生成的课程模拟摘要，示范校园健康咨询后的归档流程，未经医生实际诊疗。","created_at",Timestamp.valueOf(day.atTime(11,0))));
            db.insert("health_records",map("id","CNOTE_"+student,"student_id",student,"type","健康问诊","title","课程模拟 · 健康服务咨询归档","record_date",day.toString(),"source_id",consultation,"operator_name","系统模拟（课程示例）","summary","模拟咨询与归档记录，供查看完整服务历程，不代表真实病历。"));
            if(member==2||member==3){var external=db.optional("SELECT id FROM hospitals WHERE service_kind='external' AND enabled=TRUE ORDER BY id LIMIT 1");if(external!=null)referrals.record(student,doctorId,"consultation",consultation,str(external,"id"),"课程模拟：演示已归档问诊后的院外进一步咨询流程，不代表实际诊疗建议。","模拟资料仅供查看信息结构。真实转诊须由医生结合实际情况填写就诊安排。",true,"系统模拟（课程示例）");}
        }
        if(db.count("SELECT COUNT(*) FROM sys_users WHERE id='S002' AND role='student' AND enabled=TRUE")>0){
            db.insert("exam_schedules",map("id","CS_DEMO_FULL","hospital_id","H001","type_id","E002","exam_date",days.get(0).toString(),"start_time","11:30","end_time","12:00","capacity",1,"reserved",1,"status","开放","doctor_id",doctorId,"checkin_location","校医院前台","notes","课程模拟：展示已满额状态。"));
            numbers.insert(map("id","CYY_FULL","student_id","S002","schedule_id","CS_DEMO_FULL","status","已确认","created_at",now(),"is_simulated",true,"guide_snapshot",db.encode(guides.forSchedule("CS_DEMO_FULL"))));
            db.insert("appointment_slots",map("student_id","S002","schedule_id","CS_DEMO_FULL","appointment_id","CYY_FULL"));
        }
        db.insert("data_packages",map("package_key",key,"description","校内排班、满额预约、归档问诊与院外转诊的模拟流程资料；未修改已有账号和业务。"));auth.audit(null,"安装校园服务流程模拟资料",key);
    }
}
