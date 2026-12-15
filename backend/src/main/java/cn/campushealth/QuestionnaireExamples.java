package cn.campushealth;

import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

/** Installs the explicitly requested simulated course examples once; never changes accounts or prior answers. */
@Component @Order(100)
public class QuestionnaireExamples implements ApplicationRunner {
    static final String PACKAGE="campus-questionnaire-examples-v1";
    final Database db;final QuestionnaireQuestions questions;final LifestyleAssessment lifestyle;final AuthService auth;
    public QuestionnaireExamples(Database db,QuestionnaireQuestions questions,LifestyleAssessment lifestyle,AuthService auth){this.db=db;this.questions=questions;this.lifestyle=lifestyle;this.auth=auth;}
    void questionnaire(String id,String series,int version,String status,Map<String,Object> template,String doctor,LocalDate start,LocalDate end){
        db.insert("questionnaires",map("id",id,"series_code",series,"title",template.get("title"),"description",template.get("description"),"version",version,"status",status,"start_date",start.toString(),"end_date",end.toString(),"reviewer_id",doctor,"assessment_enabled",template.get("assessmentEnabled"),"assessment_method",template.get("assessmentMethod")));
        questions.insert(id,db.objects(template.get("questions")));
    }
    @Override @Transactional public void run(ApplicationArguments args)throws Exception{
        if(db.count("SELECT COUNT(*) FROM data_packages WHERE package_key=?",PACKAGE)>0)return;
        var doctor=db.optional("SELECT id FROM sys_users WHERE role='doctor' AND enabled=TRUE ORDER BY CASE WHEN id='S001' THEN 0 WHEN id='D001' THEN 1 ELSE 2 END,id LIMIT 1");if(doctor==null)return;
        var templates=db.json.readValue(new ClassPathResource("questionnaire-examples.json").getInputStream(),Map.class);
        var template=db.object(templates.get("lifestyle"));var questions=db.objects(template.get("questions"));lifestyle.validate(questions);
        String reviewer=str(doctor,"id");LocalDate today=today();
        int[][] profiles={{1,1,1,1,2,1,2,1},{1,1,0,1,2,1,2,1},{2,2,2,2,2,2,1,2},{1,0,1,0,1,1,3,1},{2,2,1,2,2,2,1,2},{1,1,2,1,2,1,2,1}};
        int count=0;
        for(int wave=0;wave<3;wave++){
            String survey="CHLIFE_V"+(wave+1);LocalDate day=today.minusDays(14-wave*7L);
            questionnaire(survey,"CHLIFE",wave+1,wave==2?"已发布":"已关闭",template,reviewer,today.minusDays(30),today.plusDays(90));
            for(int member=1;member<=6;member++){
                String student="S00"+member;if(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student' AND enabled=TRUE",student)==0)continue;
                var answers=new LinkedHashMap<String,Object>();int index=0;
                for(var q:questions){String code=str(q,"id");var options=(List<?>)q.get("options");
                    if(q.get("scoring")!=null){int base=profiles[member-1][index++],adjust=wave==2?1:wave==0?-1:0;if(code.equals("stress_frequency"))adjust=-adjust;int choice=Math.max(0,Math.min(options.size()-1,base+adjust));answers.put(code,options.get(choice));}
                    else if(str(q,"type").equals("多选"))answers.put(code,List.of("作息调整","活动安排"));
                    else answers.put(code,"课程模拟回答：近期课程任务较多，希望逐步调整作息与活动安排；不代表组员实际情况。");
                }
                String submission="CHSIM_"+(wave+1)+"_"+student,assessment="CHPG_"+(wave+1)+"_"+student;
                var snapshot=map("title",template.get("title"),"assessmentEnabled",true,"assessmentMethod",LifestyleAssessment.METHOD,"reviewerId",reviewer,"version",wave+1,"isSimulated",true,"seriesCode","CHLIFE");
                db.insert("questionnaire_submissions",map("id",submission,"questionnaire_id",survey,"student_id",student,"version",wave+1,"reviewer_id",reviewer,"status","模拟已归档","question_snapshot",db.encode(questions),"survey_snapshot",db.encode(snapshot),"comment","系统生成的课程模拟回答及审核示例，未经医生实际审核，不代表本人健康情况。","submitted_at",Timestamp.valueOf(day.atTime(9,0)),"reviewed_at",Timestamp.valueOf(day.atTime(10,0)),"is_simulated",true));
                for(var answer:answers.entrySet())db.insert("questionnaire_answers",map("submission_id",submission,"question_code",answer.getKey(),"answer_json",db.encode(answer.getValue())));
                var result=lifestyle.calculate(questions,answers);var rule=db.object(result.get("rule"));
                db.insert("health_assessments",map("id",assessment,"student_id",student,"submission_id",submission,"assessed_on",day.toString(),"score",result.get("score"),"level",result.get("level"),"rule_name",str(rule,"name")+" V1","explanation",result.get("explanation"),"status","模拟已归档","rule_snapshot",db.encode(rule),"input_snapshot",db.encode(answers),"question_snapshot",db.encode(questions),"dimensions_json",db.encode(result.get("dimensions"))));
                db.insert("risk_predictions",map("id","CHFX_"+(wave+1)+"_"+student,"assessment_id",assessment,"student_id",student,"level",result.get("level"),"advice",result.get("advice"),"source_snapshot",db.encode(answers),"created_at",Timestamp.valueOf(day.atTime(10,0))));
                db.insert("health_records",map("id","CHJK_"+(wave+1)+"_"+student,"student_id",student,"type","问卷评估","title","校园生活习惯四维自评（模拟）","record_date",day.toString(),"source_id",submission,"operator_name","系统模拟（课程示例）","summary","课程模拟问卷与评估，供演示查看维度、建议及历史变化，不代表组员真实健康情况。"));count++;
                // Simulated answers do not occupy submission_slots: students can still submit their own real answer.
            }
        }
        questionnaire("CH_SERVICE","CH_SERVICE",1,"已发布",db.object(templates.get("feedback")),reviewer,today,today.plusDays(90));
        questionnaire("CH_WINTER","CH_WINTER",1,"已发布",db.object(templates.get("winter")),reviewer,today,today.plusDays(90));
        db.insert("data_packages",map("package_key",PACKAGE,"description","安装三类校园问卷及"+count+"份明确标识的模拟回答和评估，未更改账号和原始业务。"));
        auth.audit(null,"安装课程模拟问卷与评估",PACKAGE);
    }
}
