// 【后端】【体检分工】解析组长与组员的项目分配，校验医生归属并保存分工快照。
package cn.campushealth;

import java.util.*;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 【后端】功能模块 · 体检组按排班确定分工。组长沿用原负责医生，组员可跨校内科室协作。
record ExamTeam(String name, Map<String,List<String>> assignments) {
    static ExamTeam parse(Database db,Object value,String lead) {
        if(value==null)return new ExamTeam("",Map.of());
        require(value instanceof Map,"体检组格式不正确。");
        var team=db.object(value);
        String name=str(team,"name").strip();
        require(!name.isEmpty()&&name.length()<=60,"请填写体检组名称，最多 60 字。");
        require(team.get("members") instanceof List<?> list && list.size()>=2 && list.size()<=ExamMeasurements.ITEMS.size(),"体检组至少需要两位医生，每人至少分配一项检查。");
        var assignments=new TreeMap<String,List<String>>();
        var seen=new HashSet<String>();
        for(Object entry:(List<?>)team.get("members")){
            require(entry instanceof Map,"请核对组员信息。");
            var member=db.object(entry);
            String doctor=text(member,"doctorId",48);
            require(!assignments.containsKey(doctor),"同一医生不能重复加入体检组。");
            require(member.get("items") instanceof List<?> list&&!list.isEmpty(),"请为每位医生分配检查项目。");
            var input=(List<?>)member.get("items");
            var keys=ExamMeasurements.ITEMS.stream().map(ExamMeasurements.Item::key).filter(input::contains).toList();
            require(keys.size()==input.size()&&keys.stream().allMatch(seen::add),"检查项目无效或重复，每项只能分配给一位医生。");
            require(keys.contains("systolic")==keys.contains("diastolic"),"请将收缩压和舒张压分配给同一位医生。");
            assignments.put(doctor,keys);
        }
        require(assignments.containsKey(lead),"负责医生是本组组长，也需要分配检查项目。");
        return new ExamTeam(name,assignments);
    }

    static List<ExamMeasurements.Item> definitions(List<?> keys){
        return ExamMeasurements.ITEMS.stream().filter(i->keys.contains(i.key())).toList();
    }

    // 【后端】 【体检分工】按排班读取组员与检查分项，组装可供查阅的分工信息。
    static List<Map<String,Object>> members(Database db,String condition,Object...args){
        var rows=db.list("""
            SELECT m.schedule_id AS scheduleId,m.doctor_id AS doctorId,u.name AS doctorName,m.items_json
            FROM exam_schedule_members m JOIN sys_users u ON u.id=m.doctor_id
            """+condition+" ORDER BY m.schedule_id,m.doctor_id",args);
        for(var m:rows){
            var keys=(List<?>)db.decode(m.remove("items_json"));
            m.put("items",keys);
            m.put("labels",definitions(keys).stream().map(ExamMeasurements.Item::label).toList());
        }
        return rows;
    }

    static Map<String,Object> snapshot(Database db,String id,String name){
        if(name.isEmpty())return null;
        return map("name",name,"members",members(db,"WHERE m.schedule_id=?",id));
    }

    void store(Database db,String id){
        db.update("DELETE FROM exam_schedule_members WHERE schedule_id=?",id);
        assignments.forEach((doctor,items)->db.insert("exam_schedule_members",
            map("schedule_id",id,"doctor_id",doctor,"items_json",db.encode(items))));
    }

    // 申请开班时按固定顺序锁定所有医生，个人排班和组内分工共用一套冲突判断。
    void validateDoctors(Database db,String lead,String hospital,boolean opening,Map<String,Object> prior){
        var doctors=new TreeSet<>(assignments.keySet());
        if(!lead.isEmpty())doctors.add(lead);
        for(var doctor:doctors){
            if(!opening&&prior!=null&&assignments.isEmpty()&&doctor.equals(str(prior,"doctor_id")))continue;
            var user=db.optional("SELECT id,role,enabled,hospital_id FROM sys_users WHERE id=? FOR UPDATE",doctor);
            require(user!=null&&doctor.equals(user.get("id"))&&"doctor".equals(user.get("role"))&&bool(user.get("enabled")),
                "请选择已启用的医生账号。");
            if(doctor.equals(lead))require(hospital.equals(user.get("hospital_id")),"负责医生必须是该医院已启用的医生。");
        }
    }
}
