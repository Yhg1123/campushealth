// 【后端】【健康跟进】保存学生主动填写的近期健康变化，供个人档案与健康画像使用。
package cn.campushealth;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@Service
public class HealthFollowupService {
    final Database db;
    final AuthService auth;
    public HealthFollowupService(Database db,AuthService auth){this.db=db;this.auth=auth;}

    @Transactional public Object add(Actor actor,Map<String,Object> request){
        actor.require("student");
        String trend=text(request,"trend",16),note=text(request,"note",1000);
        require(java.util.Set.of("好转","差不多","加重").contains(trend),"请选择有效的变化情况。");
        String id=id("HF");
        db.insert("health_followups",map("id",id,"student_id",actor.id(),"trend",trend,"note",note,"created_at",now()));
        auth.audit(actor,"登记健康自我记录",id);
        return Map.of("id",id);
    }
}
