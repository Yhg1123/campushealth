// 【后端】【健康评估】按四个生活习惯维度分别计算均值，再合成总分并确定等级。
package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

/** A transparent, self-authored teaching model, never a diagnostic scale. */
@Service
public class LifestyleAssessment {
    public static final String METHOD="campus-lifestyle-v1";
    public static final List<String> KEYS=List.of("sleep","activity","nutrition","recovery");
    public static final List<String> LABELS=List.of("睡眠与作息","活动与久坐","饮食与规律","压力与恢复");
    static final List<String> ADVICE=List.of(
        "先固定起床时间，逐步给夜间睡眠留足时间。持续睡眠困扰可向医生咨询。",
        "从适合自己的步行或轻量活动开始，在学习间隙起身活动，逐步建立规律。",
        "尽量规律进餐，增加食物种类，按个人情况搭配蔬菜水果。",
        "把任务拆成小步，安排休息并与信任的人交流。持续困扰时可寻求专业支持。");
    public void validate(List<Map<String,Object>> questions){
        var dimensions=new HashSet<String>();
        for(var q:questions){if(q.get("scoring")==null)continue;require(q.get("scoring") instanceof Map<?,?>,"题目评分配置无效。");var config=(Map<?,?>)q.get("scoring");
            require(str(q,"type").equals("单选")&&bool(q.get("required")),"参与四维评估的题目必须为必答单选题。");
            String dimension=Objects.toString(config.get("dimension"),"");require(KEYS.contains(dimension),"评分维度无效。");
            require(config.get("scores") instanceof List<?>,"请设置每个选项的分值。");var scores=(List<?>)config.get("scores");
            require(scores.size()==((List<?>)q.get("options")).size(),"每个选项都需要对应的分值。");
            for(Object score:scores)require(score instanceof Number n&&Double.isFinite(n.doubleValue())&&n.doubleValue()>=0&&n.doubleValue()<=100,"选项分值必须为0到100的数字。");dimensions.add(dimension);
        }
        require(dimensions.containsAll(KEYS),"四维评估需覆盖睡眠、活动、饮食、压力恢复四个维度。");
    }
    // 【后端】功能模块 · 健康等级评定与风险提示开发
    public static final int STABLE=80,ADJUST=60;
    public String level(Integer score){return score==null?"资料待补充":score>=STABLE?"习惯较稳定":score>=ADJUST?"建议调整":"优先关注";}
    // 【后端】功能模块 · 健康评估计分逻辑实现
    public Map<String,Object> calculate(List<Map<String,Object>> questions,Map<String,Object> answers){
        var dimensions=new ArrayList<Map<String,Object>>();double total=0;boolean complete=true;
        for(int d=0;d<KEYS.size();d++){
            var evidence=new ArrayList<Map<String,Object>>();double sum=0;boolean valid=true;
            for(var q:questions){if(!(q.get("scoring") instanceof Map<?,?>))continue;var scoring=(Map<?,?>)q.get("scoring");if(!KEYS.get(d).equals(scoring.get("dimension")))continue;
                var options=(List<?>)q.get("options");Object answer=answers.get(str(q,"id"));int index=answer==null?-1:options.indexOf(answer);var scores=(List<?>)scoring.get("scores");
                if(index<0||scores==null||index>=scores.size()||!(scores.get(index) instanceof Number n)||!Double.isFinite(n.doubleValue())||n.doubleValue()<0||n.doubleValue()>100){valid=false;continue;}
                double points=((Number)scores.get(index)).doubleValue();sum+=points;evidence.add(map("questionId",q.get("id"),"title",q.get("title"),"answer",answers.get(str(q,"id")),"score",points));
            }
            Integer score=valid&&!evidence.isEmpty()?(int)Math.round(sum/evidence.size()):null;
            if(score==null)complete=false;else total+=score;
            dimensions.add(map("id",KEYS.get(d),"label",LABELS.get(d),"score",score,"level",level(score),"advice",ADVICE.get(d),"evidence",evidence));
        }
        Integer score=complete?(int)Math.round(total/KEYS.size()):null;
        var rule=map("name","校园生活习惯四维自评（自编）","version",1,"scoringMethod",METHOD,"weights",map("sleep",25,"activity",25,"nutrition",25,"recovery",25),"thresholds",map("stable",STABLE,"adjust",ADJUST),"description","按提交时各选项的分值计算维度均值并四舍五入，再将四个维度等权平均并四舍五入。分值只反映自报习惯，不代表疾病概率。","references",List.of(map("title","CDC：成人睡眠","url","https://www.cdc.gov/sleep/about/"),map("title","WHO：身体活动","url","https://www.who.int/europe/news-room/fact-sheets/item/physical-activity"),map("title","WHO：健康饮食","url","https://www.who.int/news-room/fact-sheets/detail/healthy-diet")));
        return map("score",score,"level",level(score),"dimensions",dimensions,"rule",rule,"explanation",complete?str(rule,"description"):"部分维度没有完整答案，未生成综合分值。请补充资料后与医生沟通。","advice",dimensions.stream().filter(v->v.get("score")==null||((Number)v.get("score")).intValue()<80).map(v->v.get("label")+"："+v.get("advice")).reduce((a,b)->a+"\n"+b).orElse("继续保持相对稳定的生活习惯，定期回顾自己的变化。"));
    }
}
