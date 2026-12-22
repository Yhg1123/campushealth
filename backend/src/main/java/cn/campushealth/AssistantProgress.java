// 【后端】【智能候诊】保存候诊生成进度，供前端在正式消息到达前显示回复片段。
package cn.campushealth;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import static cn.campushealth.Database.*;

@Service
public class AssistantProgress {
    record Live(String stage,String text,long started,long updated){}
    final ConcurrentHashMap<String,Live> live=new ConcurrentHashMap<>();
    final Database db;final ConsultationService consultations;final DoctorPresence presence;
    public AssistantProgress(Database db,ConsultationService consultations,DoctorPresence presence){this.db=db;this.consultations=consultations;this.presence=presence;}
    void start(String run){long now=System.currentTimeMillis();live.entrySet().removeIf(e->now-e.getValue().updated()>120000);live.put(run,new Live("preparing","",now,now));}
    void update(String run,String stage,String text){live.computeIfPresent(run,(id,old)->new Live(stage,text,old.started(),System.currentTimeMillis()));}
    void finish(String run){live.remove(run);}
    public Object view(Actor actor,String id){
        var c=consultations.readable(actor,id);var latest=db.optional("SELECT id,sender_role,sent_at FROM consultation_messages WHERE consultation_id=? ORDER BY id DESC LIMIT 1",id);
        var source=db.optional("SELECT id FROM consultation_messages WHERE consultation_id=? AND sender_role='student' ORDER BY id DESC LIMIT 1",id);
        var run=source==null?null:db.optional("SELECT id,status,created_at,error_message FROM consultation_ai_runs WHERE source_message_id=?",source.get("id"));
        String status=run==null?"queued":str(run,"status"),stage=status,text="";long elapsed=0;
        boolean enabled=!bool(c.get("is_simulated"))&&bool(c.get("ai_enabled"))&&java.util.Set.of("待接诊","进行中").contains(str(c,"status"));
        if(!enabled)stage="idle";
        else if(presence.online(str(c,"doctor_id")))stage="handed_off";
        else if(latest==null||!str(latest,"sender_role").equals("student"))stage=status.equals("done")?"done":"idle";
        else if(run!=null&&status.equals("running")){
            var value=live.get(str(run,"id"));stage=value==null?"queued":value.stage();
            if(value!=null){text=value.text();elapsed=Math.max(0,(System.currentTimeMillis()-value.started())/1000);}
        }
        if(!java.util.Set.of("preparing","connecting","generating","saving").contains(stage))text="";
        return map("sourceMessageId",source==null?null:source.get("id"),"latestMessageId",latest==null?null:latest.get("id"),"stage",stage,"text",text,"elapsedSeconds",elapsed,"provider","DeepSeek");
    }
}
