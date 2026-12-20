package cn.campushealth;

import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 功能模块 · 健康问卷模块基础开发
@Service
public class SurveyService {
    final Database db;final AuthService auth;final WorkspaceService views;final SeedLoader questions;final LifestyleAssessment lifestyle;
    public SurveyService(Database db,AuthService auth,WorkspaceService views,SeedLoader questions,LifestyleAssessment lifestyle){this.db=db;this.auth=auth;this.views=views;this.questions=questions;this.lifestyle=lifestyle;}
    void doctor(String id){require(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='doctor' AND enabled=TRUE",id)==1,"请选择有效的审核医生。");}
    public List<Map<String,Object>> validateQuestions(Object input){require(input instanceof List<?> list&&!list.isEmpty()&&list.size()<=50,"问卷需包含 1–50 道题目。");var values=db.objects(input);var ids=new HashSet<String>();for(var q:values){String id=text(q,"id",48);require(ids.add(id),"题目编号重复。");q.put("title",text(q,"title",400));require(Set.of("单选","多选","文本").contains(str(q,"type")),"题型无效。");require(q.get("required") instanceof Boolean,"请设置题目是否必答。");require(q.get("options") instanceof List<?>,"题目选项无效。");List<?> options=(List<?>)q.get("options");if(!str(q,"type").equals("文本")){require(options.size()>=2&&options.size()<=12,"选择题需包含 2–12 个选项。");var unique=new HashSet<String>();for(Object option:options){require(option instanceof String,"选项格式无效。");String value=option.toString().trim();require(!value.isEmpty()&&value.length()<=200&&unique.add(value),"选项必须非空且不重复。");}q.put("options",options.stream().map(o->o.toString().trim()).toList());}else q.put("options",List.of());}return values;}
    // 功能模块 · 健康问卷创建与编辑功能实现
    @Transactional public Object save(Actor actor,Map<String,Object> request){
        actor.require("admin");String title=text(request,"title",160),description=str(request,"description");require(description.length()<=2000,"问卷说明过长。");LocalDate start=LocalDate.parse(text(request,"start",10)),end=LocalDate.parse(text(request,"end",10));require(!start.isAfter(end),"开始日期不能晚于截止日期。");String reviewer=text(request,"reviewerId",48);doctor(reviewer);var list=validateQuestions(request.get("questions"));String method=str(request,"assessmentMethod");if(method.isBlank())method="legacy";require(Set.of("legacy",LifestyleAssessment.METHOD).contains(method),"评估方式无效。");if(method.equals(LifestyleAssessment.METHOD)){require(bool(request.get("assessmentEnabled")),"四维评估需要启用生成评估。");lifestyle.validate(list);}
        // 功能模块 · 问卷版本管理与历史记录功能完善
        String requested=str(request,"id"),id=requested.isEmpty()?id("WJ"):requested,series=str(request,"seriesCode");int version;
        if(requested.isEmpty()){
            if(series.isEmpty()){series=id;version=1;}else{var prior=db.list("SELECT id,version FROM questionnaires WHERE series_code=? ORDER BY id FOR UPDATE",series);require(!prior.isEmpty(),"来源问卷系列不存在。");version=prior.stream().mapToInt(r->((Number)r.get("version")).intValue()).max().orElse(0)+1;}
            db.insert("questionnaires",map("id",id,"series_code",series,"title",title,"description",description,"version",version,"status","草稿","start_date",start.toString(),"end_date",end.toString(),"reviewer_id",reviewer,"assessment_enabled",bool(request.get("assessmentEnabled")),"assessment_method",method));
        }else{
            var prior=db.one("SELECT * FROM questionnaires WHERE id=? FOR UPDATE",id);conflict(str(prior,"status").equals("草稿"),"已发布问卷不可覆盖，请创建新版本。");
            db.update("UPDATE questionnaires SET title=?,description=?,start_date=?,end_date=?,reviewer_id=?,assessment_enabled=?,assessment_method=? WHERE id=?",title,description,start.toString(),end.toString(),reviewer,bool(request.get("assessmentEnabled")),method,id);
            db.update("DELETE FROM questionnaire_options WHERE question_id IN (SELECT id FROM questionnaire_questions WHERE questionnaire_id=?)",id);db.update("DELETE FROM questionnaire_questions WHERE questionnaire_id=?",id);
        }
        questions.insertQuestions(id,list);auth.audit(actor,"保存问卷草稿",id);return Map.of("id",id);
    }
    // 功能模块 · 问卷发布与学生在线填写开发
    @Transactional public void publish(Actor actor,String id){actor.require("admin");var s=db.one("SELECT * FROM questionnaires WHERE id=? FOR UPDATE",id);conflict(str(s,"status").equals("草稿"),"只有草稿可以发布。");require(!LocalDate.parse(str(s,"end_date")).isBefore(today()),"截止日期已过，请先修改草稿。");doctor(str(s,"reviewer_id"));var validated=validateQuestions(views.survey(id).get("questions"));if(str(s,"assessment_method").equals(LifestyleAssessment.METHOD))lifestyle.validate(validated);db.update("UPDATE questionnaires SET status='已关闭' WHERE series_code=? AND status='已发布'",s.get("series_code"));db.update("UPDATE questionnaires SET status='已发布' WHERE id=?",id);auth.audit(actor,"发布问卷 V"+s.get("version"),id);}
    @Transactional public void close(Actor actor,String id){actor.require("admin");conflict(db.update("UPDATE questionnaires SET status='已关闭' WHERE id=? AND status='已发布'",id)==1,"只有已发布问卷可以关闭。");auth.audit(actor,"关闭问卷",id);}
    public Map<String,Object> answers(List<Map<String,Object>> questions,Map<String,Object> supplied){var clean=new LinkedHashMap<String,Object>();for(var q:questions){String code=str(q,"id"),type=str(q,"type");Object value=supplied.get(code);var options=(List<?>)q.get("options");if(type.equals("多选")){require(value instanceof List<?>,"请填写："+q.get("title"));var list=(List<?>)value;require(new HashSet<>(list).size()==list.size()&&options.containsAll(list),"选项不属于当前问卷版本。");require(!bool(q.get("required"))||!list.isEmpty(),"请完成必答题："+q.get("title"));clean.put(code,list);}else{require(value instanceof String,"请填写："+q.get("title"));String text=value.toString().trim();require(text.length()<=2000,"答案过长。");require(!bool(q.get("required"))||!text.isEmpty(),"请完成必答题："+q.get("title"));if(type.equals("单选"))require(text.isEmpty()||options.contains(text),"选项不属于当前问卷版本。");clean.put(code,text);}}return clean;}
    // 功能模块 · 数据库事务与数据一致性完善
    @Transactional public Object submit(Actor actor,String id,Map<String,Object> request){
        actor.require("student");var raw=db.one("SELECT * FROM questionnaires WHERE id=? FOR UPDATE",id);conflict(str(raw,"status").equals("已发布")&&!LocalDate.parse(str(raw,"start_date")).isAfter(today())&&!LocalDate.parse(str(raw,"end_date")).isBefore(today()),"问卷已关闭或不在填写时间内。");doctor(str(raw,"reviewer_id"));var survey=views.survey(id);require(request.get("version") instanceof Number&&((Number)request.get("version")).intValue()==((Number)raw.get("version")).intValue(),"问卷版本已变化，请重新填写。");require(request.get("answers") instanceof Map<?,?>,"问卷答案格式无效。");var clean=answers(db.objects(survey.get("questions")),db.object(request.get("answers")));
        conflict(db.count("SELECT COUNT(*) FROM submission_slots WHERE student_id=? AND questionnaire_id=? AND version=?",actor.id(),id,raw.get("version"))==0,"当前版本已提交，请查看审核进度。");String submission=id("TJ");
        var snapshot=map("title",raw.get("title"),"assessmentEnabled",bool(raw.get("assessment_enabled")),"reviewerId",raw.get("reviewer_id"),"version",raw.get("version"),"assessmentMethod",raw.get("assessment_method"),"seriesCode",raw.get("series_code"));
        db.insert("questionnaire_submissions",map("id",submission,"questionnaire_id",id,"student_id",actor.id(),"version",raw.get("version"),"reviewer_id",raw.get("reviewer_id"),"status","待审核","question_snapshot",db.encode(survey.get("questions")),"survey_snapshot",db.encode(snapshot),"comment","","submitted_at",now()));
        for(var answer:clean.entrySet())db.insert("questionnaire_answers",map("submission_id",submission,"question_code",answer.getKey(),"answer_json",db.encode(answer.getValue())));
        db.insert("submission_slots",map("student_id",actor.id(),"questionnaire_id",id,"version",raw.get("version"),"submission_id",submission));auth.audit(actor,"提交健康问卷",submission);return Map.of("id",submission);
    }
    // 功能模块 · 健康问卷审核与退回修改功能开发
    @Transactional public void review(Actor actor,String id,Map<String,Object> request){
        actor.require("doctor");var raw=db.one("SELECT * FROM questionnaire_submissions WHERE id=? FOR UPDATE",id);if(!actor.id().equals(str(raw,"reviewer_id")))throw new ApiException(403,"只有分配的审核医生可以审核。");conflict(str(raw,"status").equals("待审核"),"该提交已被审核。");require(request.get("approve") instanceof Boolean,"请指定审核结果。");boolean approve=bool(request.get("approve"));String comment=str(request,"comment").trim();require(comment.length()<=1000&&(approve||!comment.isEmpty()),"退回时必须填写审核意见（最多 1000 字）。");
        if(approve){var submission=views.submissions("WHERE id=?",id).getFirst();if(bool(db.object(submission.get("surveySnapshot")).get("assessmentEnabled")))assess(actor,submission);else db.insert("health_records",map("id",id("JK"),"student_id",raw.get("student_id"),"type","问卷反馈","title",db.object(submission.get("surveySnapshot")).get("title"),"record_date",today().toString(),"source_id",id,"operator_name",actor.name(),"summary","问卷已核对。本问卷用于收集反馈，不生成健康评分或风险结论。"));}else db.update("DELETE FROM submission_slots WHERE submission_id=?",id);
        db.update("UPDATE questionnaire_submissions SET status=?,comment=?,reviewed_at=? WHERE id=?",approve?"已通过":"已退回",comment.isEmpty()?"资料已核对。":comment,now(),id);auth.audit(actor,approve?"通过问卷审核":"退回问卷",id);
    }
    // 验收入口 · 数据库与健康评估成果整理
    void assess(Actor actor,Map<String,Object> submission){
        var metadata=db.object(submission.get("surveySnapshot"));var snapshot=db.objects(submission.get("questionSnapshot"));var answers=db.object(submission.get("answers"));
        var rule=db.optional("SELECT id,series_code AS seriesCode,name,type,version,enabled,description,scoring_method AS scoringMethod FROM assessment_rules WHERE enabled=TRUE AND type='评级规则' ORDER BY version DESC,id LIMIT 1");
        Integer score=null;if(bool(metadata.get("assessmentEnabled"))&&rule!=null&&str(rule,"scoringMethod").equals("option-index-v1")){var scored=snapshot.stream().filter(q->str(q,"type").equals("单选")).limit(2).toList();boolean complete=!scored.isEmpty();double total=0;for(var q:scored){var options=(List<?>)q.get("options");int index=options.indexOf(answers.get(str(q,"id")));if(index<0||options.size()<2)complete=false;else total+=(double)index/(options.size()-1);}if(complete)score=(int)Math.round(total/scored.size()*100);}
        String level=score==null?"资料待补充":score>=80?"习惯较稳定":"持续关注",name=rule==null?"无可用教学评级规则":str(rule,"name")+" V"+rule.get("version"),assessment=id("PG");
        Object dimensions=List.of();
        String explanation=score==null?"缺少评分开关、有效规则或完整答案，未生成分值。":"按提交时前两道单选题的选项序号分别归一化后取均值，仅用于教学流程演示，不对应临床量表。";
        String advice=score==null?"资料不足，请补充相关信息后咨询医生。":"可与负责医生讨论作息和日常运动安排。本结果为教学规则参考。";
        if(str(metadata,"assessmentMethod").equals(LifestyleAssessment.METHOD)){var evaluation=lifestyle.calculate(snapshot,answers);score=(Integer)evaluation.get("score");level=str(evaluation,"level");rule=db.object(evaluation.get("rule"));name=str(rule,"name")+" V1";dimensions=evaluation.get("dimensions");explanation=str(evaluation,"explanation");advice=str(evaluation,"advice");}
        db.insert("health_assessments",map("id",assessment,"student_id",submission.get("studentId"),"submission_id",submission.get("id"),"assessed_on",today().toString(),"score",score,"level",level,"rule_name",name,"explanation",explanation,"status","已归档","dimensions_json",db.encode(dimensions),"rule_snapshot",rule==null?null:db.encode(rule),"input_snapshot",db.encode(answers),"question_snapshot",db.encode(snapshot)));
        db.insert("risk_predictions",map("id",id("FX"),"assessment_id",assessment,"student_id",submission.get("studentId"),"level",level,"advice",advice,"source_snapshot",db.encode(answers),"created_at",now()));
        db.insert("health_records",map("id",id("JK"),"student_id",submission.get("studentId"),"type","问卷评估","title",metadata.get("title"),"record_date",today().toString(),"source_id",submission.get("id"),"operator_name",actor.name(),"summary","问卷已审核通过，保存了题目、答案、规则快照与教学评估说明。"));
    }
}
