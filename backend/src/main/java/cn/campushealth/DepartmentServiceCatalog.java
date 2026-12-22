// 【后端】【体检排班】生成科室服务目录，将体检项目、负责医生与可预约时段关联。
package cn.campushealth;

import com.fasterxml.jackson.core.type.TypeReference;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

/** Additive, once-per-release catalog installation; never resets maintained users or bookings. */
@Component @Order(300)
public class DepartmentServiceCatalog implements ApplicationRunner {
    static final String KEY="department-services-v1";
    final Database db;final AuthService auth;
    public DepartmentServiceCatalog(Database db,AuthService auth){this.db=db;this.auth=auth;}

    @Override @Transactional public void run(ApplicationArguments args)throws Exception{
        if(db.count("SELECT COUNT(*) FROM data_packages WHERE package_key=?",KEY)>0)return;
        var catalog=db.json.readValue(new ClassPathResource("department-services.json").getInputStream(),new TypeReference<Map<String,Object>>(){});
        for(var source:db.objects(catalog.get("sources")))db.insert("service_catalog_references",map("catalog_key",KEY,"source_key",source.get("id"),"title",source.get("title"),"publisher",source.get("publisher"),"source_url",source.get("url"),"scope_note",source.get("scope"),"accessed_on",today().toString()));
        var dates=new ArrayList<LocalDate>();LocalDate cursor=today();
        while(dates.size()<15){cursor=cursor.plusDays(1);if(cursor.getDayOfWeek()!=DayOfWeek.SATURDAY&&cursor.getDayOfWeek()!=DayOfWeek.SUNDAY)dates.add(cursor);}
        for(var department:db.objects(catalog.get("departments"))){
            var hospital=db.optional("SELECT * FROM hospitals WHERE id=? AND enabled=TRUE AND service_kind='campus'",department.get("id"));
            if(hospital==null)continue;
            // Only fill missing/default descriptions. Preserve custom locations, contacts and hours.
            var defaultDescriptions=Set.of("常规体检、项目安排与检查结果说明。","日常健康问题、生活习惯与校园健康服务咨询。","运动健康服务咨询与检查安排。");
            if(str(hospital,"description").isBlank()||defaultDescriptions.contains(str(hospital,"description")))db.update("UPDATE hospitals SET description=?,version=version+1 WHERE id=?",department.get("description"),hospital.get("id"));
            if(str(hospital,"hours").equals("以开放排班为准"))db.update("UPDATE hospitals SET hours=?,version=version+1 WHERE id=?","工作日 08:30–11:30、14:00–16:30，以已确认排班为准",hospital.get("id"));
            String doctor=doctorFor(hospital,department);
            var services=db.objects(department.get("services"));
            for(var service:services)if(db.count("SELECT COUNT(*) FROM exam_types WHERE id=?",service.get("id"))==0){
                db.insert("exam_types",map("id",service.get("id"),"name",service.get("name"),"description",service.get("description"),"duration",service.get("duration"),"preparation",service.get("preparation"),"service_flow",String.join("\n",db.objects(department.get("flow")).stream().map(step->str(step,"text")).toList()),"enabled",true));
            }
            for(int index=0;index<dates.size();index++){
                var service=services.get(index%services.size());
                var type=db.optional("SELECT * FROM exam_types WHERE id=? AND enabled=TRUE",service.get("id"));
                if(type==null)continue;
                for(int part=0;part<2;part++){
                    String from=part==0?"08:30":"14:00",to=part==0?"11:30":"16:30",date=dates.get(index).toString();
                    if(db.count("SELECT COUNT(*) FROM exam_schedules WHERE hospital_id=? AND type_id=? AND exam_date=? AND start_time=? AND end_time=?",hospital.get("id"),type.get("id"),date,from,to)>0)continue;
                    // Do not double-book an existing clinician across different services.
                    if(db.count("SELECT COUNT(*) FROM exam_schedules WHERE doctor_id=? AND exam_date=? AND status='开放' AND start_time<? AND end_time>?",doctor,date,to,from)>0)continue;
                    int minutes=(int)ChronoUnit.MINUTES.between(LocalTime.parse(from),LocalTime.parse(to));
                    int capacity=Math.min(6,minutes/((Number)type.get("duration")).intValue());
                    if(capacity<1)continue;
                    db.insert("exam_schedules",map("id","CAT11_"+str(hospital,"id")+"_"+date.replace("-","")+"_"+part,"hospital_id",hospital.get("id"),"type_id",type.get("id"),"exam_date",date,"start_time",from,"end_time",to,"capacity",capacity,"reserved",0,"status","开放","doctor_id",doctor,"checkin_location",str(hospital,"name")+"报到：先到校医院前台核验预约，具体房间按现场指引。","notes",service.get("notes")));
                }
            }
        }
        db.insert("data_packages",map("package_key",KEY,"description","科室服务参考目录。项目说明参考公开健康资料；日期、名额与接诊组均为本项目配置，不是外部机构的真实挂号信息。未生成学生预约、检查结果或个人健康资料。"));
        auth.audit(null,"补全科室服务与未来排班",KEY);
    }

    String doctorFor(Map<String,Object> hospital,Map<String,Object> department){
        var doctor=db.optional("SELECT id FROM sys_users WHERE role='doctor' AND enabled=TRUE AND registration_status='approved' AND hospital_id=? ORDER BY CASE WHEN name LIKE '%测试%' THEN 1 ELSE 0 END,id LIMIT 1",hospital.get("id"));
        if(doctor!=null)return str(doctor,"id");
        String username=str(department,"account");
        if(db.count("SELECT COUNT(*) FROM sys_users WHERE username=?",username)>0)username+="_"+UUID.randomUUID().toString().substring(0,8);
        String id=id("CT");
        // A service team is an organizational account, not an invented clinician.
        // Discard the random secret; the administrator must reset it before use.
        String secret=UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","");
        db.insert("sys_users",map("id",id,"username",username,"password_hash",auth.hashPassword(secret),"role","doctor","name",str(hospital,"name")+"接诊组","department",hospital.get("name"),"phone","未登记","hospital_id",hospital.get("id"),"enabled",true,"must_change_password",true,"registration_status","approved","registration_note","科室服务接诊组账号；由管理员重置登录口令并交由实际接诊人员使用。"));
        return id;
    }
}
