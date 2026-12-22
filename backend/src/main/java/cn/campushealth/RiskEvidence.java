// 【后端】【风险复核】从体检所见、可比测量和问卷分数中整理复核依据。
package cn.campushealth;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import static cn.campushealth.Database.*;

// 【后端】功能模块 · 病情预测。规则只提出核对事项，不能把原始读数、自述或问卷分数当成诊断。
final class RiskEvidence {
    static final String VERSION = "campus-review-v1";
    static final int SYS = 140, DIA = 90;
    static final BigDecimal LOW = new BigDecimal("18.5"), HIGH = new BigDecimal("24");
    static final int MAX_POINTS = 5;

    static Map<String,Object> rule(Map<String,Object> active) {
        return map("method", VERSION, "reminder",active, "points",MAX_POINTS,
            "measurements","同项取最近 "+MAX_POINTS+" 次实测值，差值为最近一次减前一次。血压和体质指数仅提示医生核对成人参考条件。",
            "pressure","测量时已满 18 岁，收缩压 ≥ "+SYS+" 或舒张压 ≥ "+DIA+" mmHg。单次测量不能确诊。",
            "bmi","测量时已满 18 岁，同次体重 (kg) ÷ 身高 (m)²，未舍入值 < "+LOW+" 或 ≥ "+HIGH+"。特殊人群适用性由医生确认。",
            "survey","四维自评任一维度低于 "+LifestyleAssessment.ADJUST+" 分时核对对应回答。基础评分仅供参考。",
            "history","仅纳入授权的自述。相关事项与指标或问卷同时出现时，提示医生交叉核实，不自动判定疾病。",
            "report","体检医生建议咨询或明确登记异常、需复查的项目，交由医生核实。其他自由文本不自动解读。",
            "sources",List.of(
                map("title","国家卫生健康委 · 成人高血压食养指南（2023 年版）","url","https://www.nhc.gov.cn/cms-search/downFiles/63f752a17cfd4b4781f744477561866f.pdf#page=4"),
                map("title","国家卫生健康委 · 体重管理指导原则（2024 年版）","url","https://www.nhc.gov.cn/ylyjs/zcwj/202412/75cb79c171c94def9e768193e65484f7/files/1736390749000_59785.pdf#page=16")));
    }

    record Exam(String id, LocalDate date, String title, Map<String,Object> readings,
                List<Map<String,Object>> findings, boolean consult) {}

    static boolean adult(String birth, LocalDate on) {
        try { return !LocalDate.parse(birth).plusYears(18).isAfter(on); }
        catch (java.time.DateTimeException ex) { return false; }
    }

    private static BigDecimal number(Object value) {
        return value instanceof Number n ? new BigDecimal(n.toString()) : null;
    }

    private static void point(Map<String,List<Map<String,Object>>> series, Exam exam,
                              String key, BigDecimal value, String unit) {
        if(value==null)return;
        var points=series.computeIfAbsent(key,k->new ArrayList<>());
        if(points.size()<MAX_POINTS)points.add(map("date",exam.date().toString(),"value",value,
            "unit",unit,"appointmentId",exam.id(),"title",exam.title()));
    }

    // 输入按测量日期倒序。专项检查缺项时跳过，不把空值计为 0，也不拼接不同报告的身高和体重。
    static Map<String,Object> collect(List<Exam> exams,String birth,String history,Map<String,Object> survey,
                                      List<Map<String,Object>> dimensions) {
        var series=new LinkedHashMap<String,List<Map<String,Object>>>();
        var eligibility=map();
        var alerts=new ArrayList<String>();
        var gaps=new ArrayList<String>();
        if(exams.isEmpty())gaps.add("尚无可用的本人已归档体检报告。");
        boolean pressureChecked=false, bmiChecked=false;
        for(var exam:exams) {
            var v=exam.readings();
            for(var item:ExamMeasurements.ITEMS)if(item.kind().equals("number"))
                point(series,exam,item.label(),number(v.get(item.key())),item.unit());
            boolean eligible=adult(birth,exam.date());
            var sys=number(v.get("systolic"));
            var dia=number(v.get("diastolic"));
            if(!pressureChecked && sys!=null && dia!=null) {
                pressureChecked=true;
                eligibility.put("pressure",eligible);
                if(!eligible)gaps.add("血压测量时未满 18 岁或生日不详，未套用成人参考值。");
                else if(sys.doubleValue()>=SYS || dia.doubleValue()>=DIA)
                    alerts.add(exam.date()+" 血压 "+sys.stripTrailingZeros().toPlainString()+"/"+dia.stripTrailingZeros().toPlainString()+" mmHg，需核对测量条件与复测情况。");
            }
            var h=number(v.get("height"));
            var w=number(v.get("weight"));
            if(h!=null && w!=null && h.signum()>0 && w.signum()>0) {
                var square=h.movePointLeft(2).pow(2);
                var bmi=w.divide(square,2,RoundingMode.HALF_UP);
                point(series,exam,"体质指数",bmi,"kg/m²");
                if(!bmiChecked) {
                    bmiChecked=true;
                    eligibility.put("bmi",eligible);
                    if(!eligible)gaps.add("身高体重测量时未满 18 岁或生日不详，未套用成人参考值。");
                    else if(w.compareTo(square.multiply(LOW))<0 || w.compareTo(square.multiply(HIGH))>=0)
                        alerts.add(exam.date()+" 体质指数约 "+bmi+" kg/m²，需核对原始读数和成人参考范围的适用性。");
                }
            }
        }
        if(!exams.isEmpty()) {
            var latest=exams.getFirst();
            if(latest.consult())alerts.add("体检报告中医生建议进一步咨询。");
            for(var item:latest.findings())if(Set.of("异常","需复查","建议复查","可疑异常").contains(str(item,"value").strip()))
                alerts.add(str(item,"label")+"登记为“"+str(item,"value")+"”，需核对报告。");
        }
        var metrics=new ArrayList<Map<String,Object>>();
        series.forEach((label,points)->{
            var delta=points.size()<2?null:number(points.getFirst().get("value")).subtract(number(points.get(1).get("value")));
            metrics.add(map("label",label,"points",points,"delta",delta));
        });

        if(survey==null)gaps.add("暂无已通过审核并生成评估的本人问卷。");
        else if(survey.get("score")==null)gaps.add("问卷计分依据不足，未生成可用总分。");
        for(var d:dimensions) {
            if(d.get("score") instanceof Number score && score.doubleValue()<LifestyleAssessment.ADJUST)
                alerts.add(str(d,"label")+"自评 "+score.intValue()+" 分，建议结合对应选项核对。");
        }
        if(history.isBlank() || Set.of("未填写","未确认","不清楚","未知","未登记").contains(history))
            gaps.add("未提供可供本次复核的病史，不推定为无病史。");
        else if(!Set.of("无","无。","无既往病史","无病史").contains(history))
            alerts.add(alerts.isEmpty()?"有自述病史或用药资料，请核实具体情况。":"请结合自述病史或用药资料，核实与上述事项的关联。");
        return map("adultAtMeasurement",eligibility,"metrics",metrics,"alerts",alerts,"gaps",gaps,"history",history,
            "exam",exams.isEmpty()?null:map("id",exams.getFirst().id(),"date",exams.getFirst().date().toString(),
                "title",exams.getFirst().title(),"findings",exams.getFirst().findings(),"consult",exams.getFirst().consult()),
            "survey",survey);
    }
}
