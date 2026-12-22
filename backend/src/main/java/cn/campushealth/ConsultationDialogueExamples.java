// 【后端】【预置资料】准备多轮问诊示例，用于回看候诊对话和医生交接。
package cn.campushealth;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Component @Order(210)
public class ConsultationDialogueExamples implements ApplicationRunner {
    final Database db;final AuthService auth;
    public ConsultationDialogueExamples(Database db,AuthService auth){this.db=db;this.auth=auth;}
    record Scene(String title,String first,String question,String detail,String response,String doctor,String thanks,String followup,String brief){}
    static final List<Scene> SCENES=List.of(
        new Scene("运动后膝盖不适与校内就诊","昨天跑步后膝盖有些不舒服，想了解应该先怎么向校医院说明情况。","可以先补充不适从什么时候开始、有没有碰撞，以及行走是否受影响；这些信息有助于医生了解情况。","昨天下午跑步结束后开始，没有碰撞，目前还能走路，但上楼时会不舒服。","已整理：运动后出现不适，上楼时更明显，具体原因需要医生进一步了解。请继续补充有没有肿胀或明显加重；紧急不适不要等待在线回复。","我会结合你补充的情况进一步了解。先暂停引起不适的跑步活动；如明显加重或影响行走，请及时寻求专业帮助。校内接诊安排以实际开放服务为准。","好的，我先把时间和不适的变化记下来，按实际服务安排到校医院了解。","到场时把不适的部位、开始时间、诱因和变化告诉接诊人员；如有既往相关报告，可以一并携带。","主诉：跑步后膝盖不适，上楼时更明显。\n已知：无碰撞描述，仍能行走。\n待补充：肿胀情况、变化及既往相关情况。\n交接：需要医生核实与面诊，不作确定诊断。"),
        new Scene("作息不规律与白天疲倦","最近赶课程作业，睡得比较晚，白天上课容易疲倦，想先整理一下要告诉医生的信息。","可以补充最近几天的入睡和起床时间、变化持续多久，以及对学习生活的影响。","大约一周了，周末和上课日的作息差别比较大，其他情况暂时没有整理。","可以先记录几天的实际作息和白天状态，供医生了解。未提供的信息会保留为空，不据此判断疾病。","建议把近期作息、疲倦的时间和对学习的影响带来沟通。如果不适持续或明显影响生活，可按校内开放服务安排进一步咨询。","明白了，我先记录，不直接把这个当成某种疾病。","后续沟通时可以继续补充变化。服务记录会保留，具体处理以实际接诊和评估为准。","主诉：近期作息变化后白天疲倦。\n已知：持续约一周，周末与工作日差异较大。\n待补充：具体时间、影响程度和其他相关情况。\n交接：以原始记录为依据，由医生核实。"),
        new Scene("体检前准备与报告查看","我想预约校内体检，想了解预约后在哪里看报到地点和检查准备。","可以先确认已选的日期、时间段和体检类型。预约成功后打开体检指引，可查看对应安排。","已经找到我的预约，主要是不清楚准备要求和完成后报告在哪里看。","报到地点、负责医生和准备要求应以本次预约指引及科室通知为准；结果归档后可从健康档案查看来源记录。","请按本次预约页面的准备说明执行，不根据通用示例自行调整。对准备要求有疑问时，先向实际接诊科室核实。","好的，我会先核对本次指引，再按预约的日期和时段到场。","到场后按指引核验预约信息。体检结果由负责医生录入并归档，学生端会显示对应记录。","咨询事项：预约后的指引、准备要求及报告入口。\n已知：学生已能找到本人预约。\n待核实：以具体预约和科室通知为准。\n交接：服务流程说明，无诊断结论。"),
        new Scene("长时间学习后的不适信息整理","最近连续坐着学习比较久，想问校内咨询时要怎么描述自己的不适。","可以说明不适的具体部位、出现时间、持续多久，以及与学习或活动的关系。","主要是在长时间学习后出现，休息后会有变化，但还没有记录清楚。","可以把出现和变化的时间记录下来，帮助医生判断需要进一步了解哪些情况。在线信息整理不等于诊断。","先根据自身情况安排适当学习间歇，并记录不适变化。若持续、明显加重或影响日常活动，应及时进一步就诊。","我先把信息整理好，之后再向校医院咨询。","下次沟通可以补充部位、频率、诱因和变化；未提供的内容不作推测。","主诉：长时间学习后出现未明确部位的不适。\n已知：休息后有变化。\n待补充：部位、频率、程度、诱因与相关情况。\n交接：由医生核实，避免根据有限文字作诊断。"),
        new Scene("考试前紧张与校园咨询入口","临近考试有点紧张，想了解怎样把情况说明清楚，以及到哪里咨询。","可以先补充紧张持续多久，对睡眠、学习或日常生活是否有影响，以及希望获得什么帮助。","主要是最近几天，会担心复习安排，想先了解校园内有哪些咨询服务。","已整理你的服务诉求：了解校园咨询入口和后续安排。具体服务由实际接待人员说明，不根据这段文字判断心理或身体疾病。","可以先通过校园健康服务入口说明诉求，由实际接待人员核实合适的服务安排。若困扰持续或影响生活，建议及时获得专业支持。","好的，我会按真实服务安排继续咨询，不只依赖在线示例。","后续可补充持续时间、对生活的影响及希望解决的问题。遇到紧急情况应及时求助，不等待在线消息。","咨询诉求：考试前紧张与校园服务入口。\n已知：近几天担心复习安排。\n待补充：持续时间和对日常生活的影响。\n交接：咨询支持与服务安排，不作诊断。")
    );
    @Override @Transactional public void run(ApplicationArguments args){
        String key="campus-dialogue-examples-v1";if(db.count("SELECT COUNT(*) FROM data_packages WHERE package_key=?",key)>0)return;
        var doctor=db.optional("SELECT u.id FROM sys_users u JOIN hospitals h ON h.id=u.hospital_id WHERE u.role='doctor' AND u.enabled=TRUE AND h.enabled=TRUE AND h.service_kind='campus' ORDER BY CASE WHEN u.id='S001' THEN 0 ELSE 1 END,u.id LIMIT 1");
        if(doctor==null)return;String doctorId=str(doctor,"id");
        for(int member=1;member<=6;member++){
            String student="S00"+member;if(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student' AND enabled=TRUE",student)==0)continue;
            for(int part=0;part<2;part++){
                Scene scene=SCENES.get((member-1+part*2)%SCENES.size());String id="CDLG_"+student+"_"+part;boolean closed=true;
                LocalDate day=today().minusDays(part+1);var start=day.atTime(10,0);
                db.insert("consultations",map("id",id,"student_id",student,"doctor_id",doctorId,"subject","课程模拟 · "+scene.title(),"description","预置多轮沟通示例，不代表组员真实健康状况或实际诊疗；其中AI内容未调用实时模型。","status",closed?"已结束":"进行中","created_at",Timestamp.valueOf(start),"is_simulated",true,"ai_enabled",false));
                message(id,student,"student","课程模拟情景："+scene.first(),Timestamp.valueOf(start));
                message(id,null,"ai",scene.question(),Timestamp.valueOf(start.plusMinutes(1)));
                message(id,student,"student",scene.detail(),Timestamp.valueOf(start.plusMinutes(3)));
                Object source=db.one("SELECT MAX(id) AS id FROM consultation_messages WHERE consultation_id=? AND sender_role='student'",id).get("id");
                message(id,null,"ai",scene.response(),Timestamp.valueOf(start.plusMinutes(4)));
                message(id,doctorId,"doctor",scene.doctor(),Timestamp.valueOf(start.plusMinutes(20)));
                message(id,student,"student",scene.thanks(),Timestamp.valueOf(start.plusMinutes(24)));
                message(id,doctorId,"doctor",scene.followup(),Timestamp.valueOf(start.plusMinutes(28)));
                db.insert("consultation_ai_runs",map("id","CDBRIEF_"+student+"_"+part,"consultation_id",id,"source_message_id",source,"status","example","doctor_brief","课程模拟交接示例（预置内容，非实时AI生成）\n"+scene.brief(),"created_at",Timestamp.valueOf(start.plusMinutes(4)),"updated_at",Timestamp.valueOf(start.plusMinutes(4))));
                if(closed){String summary="课程模拟记录，非真实诊疗。\n沟通主题："+scene.title()+"。\n"+scene.brief();db.insert("clinical_notes",map("consultation_id",id,"doctor_id",doctorId,"summary",summary,"created_at",Timestamp.valueOf(start.plusMinutes(30))));db.insert("health_records",map("id","CDREC_"+student+"_"+part,"student_id",student,"type","健康问诊","title","课程模拟 · "+scene.title(),"record_date",day.toString(),"source_id",id,"operator_name","系统模拟（课程示例）","summary",summary));}
            }
        }
        db.insert("data_packages",map("package_key",key,"description","为当前学生账号安装两组七轮课程模拟消息，包含预置AI问答、医生接管、交接示例与归档；问诊均为只读已结束记录，不调用外部API，不修改原有问诊或账号。"));auth.audit(null,"安装多轮模拟问诊资料",key);
    }
    void message(String consultation,String sender,String role,String content,Timestamp at){
        db.insert("consultation_messages",map("consultation_id",consultation,"sender_id",sender,"sender_role",role,"content",role.equals("ai")?"课程模拟 · AI候诊示例（预置内容）\n"+content:content,"sent_at",at,"ai_provider",role.equals("ai")?"课程模拟":"","ai_model",role.equals("ai")?"local-example":""));
    }
}
