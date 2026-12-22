// 【后端】【操作日志】组织管理员修改记录的摘要和字段差异，兼容旧日志格式。
package cn.campushealth;

import java.util.*;
import static cn.campushealth.Database.*;

/** 操作日志只摘录业务名称、时间和变更项，禁止直接拼接请求体、病历或答卷。 */
final class AuditDetails {
    private AuditDetails() {}
    private static final Map<String,String> ENTITIES = Map.of(
        "users","账号", "hospitals","服务机构", "schedules","体检排班", "types","体检类型",
        "rules","评估规则", "banners","首页海报", "登录页海报","登录页海报");
    private static final Map<String,String> FIELDS = Map.ofEntries(
        Map.entry("name","名称"),Map.entry("username","登录账号"),Map.entry("phone","联系方式"),
        Map.entry("department","班级或所属单位"),Map.entry("hospital_id","校内科室"),
        Map.entry("external_hospital_id","所属院外机构"),Map.entry("enabled","启用状态"),
        Map.entry("service_kind","机构用途"),Map.entry("address","服务地址"),Map.entry("hours","服务时间"),
        Map.entry("description","说明"),Map.entry("duration","预计时长"),Map.entry("preparation","准备要求"),
        Map.entry("service_flow","到场流程"),Map.entry("doctor_id","负责医生"),Map.entry("type_id","体检类型"),
        Map.entry("exam_date","排班日期"),Map.entry("start_time","开始时间"),Map.entry("end_time","结束时间"),
        Map.entry("status","开放状态"),Map.entry("capacity","预约名额"),Map.entry("checkin_location","报到地点"),
        Map.entry("notes","备注"),Map.entry("title","标题"),Map.entry("second_line","标题第二行"),
        Map.entry("subtitle","副标题"),Map.entry("label","标签"),Map.entry("theme","主题"),
        Map.entry("image_id","图片"),Map.entry("sort_order","展示顺序"),Map.entry("content","公告正文"),
        Map.entry("starts_on","展示开始日期"),Map.entry("ends_on","展示截止日期"),
        Map.entry("kind","海报类型"),Map.entry("presentation","展示方式"),Map.entry("questionnaire_id","关联问卷"));

    static String adminChange(String kind, Map<String,Object> row, Map<String,Object> prior) {
        String subject=switch(kind){
            case "users" -> WorkspaceService.roleLabel(str(row,"role"))+"账号「"+str(row,"name")+"」";
            case "hospitals" -> ("external".equals(str(row,"service_kind"))?"院外机构":"校内科室")+"「"+str(row,"name")+"」";
            case "types" -> "体检项目「"+str(row,"name")+"」";
            case "schedules" -> str(row,"exam_date")+" "+str(row,"start_time")+"–"+str(row,"end_time")+"，"+row.get("capacity")+" 个名额";
            case "rules" -> edition(row,"name");
            case "banners","login-banners" -> "《"+str(row,"title")+str(row,"second_line")+"》";
            default -> "管理资料";
        };
        if(prior==null || kind.equals("rules")){
            if(kind.equals("schedules"))return subject+"，"+str(row,"status");
            return subject+(bool(row.get("enabled"))?"，已启用":"，未启用");
        }
        var changes=new ArrayList<String>();
        row.forEach((key,value)->{
            if(!FIELDS.containsKey(key))return;
            boolean same=key.equals("enabled")?bool(prior.get(key))==bool(value):str(prior,key).equals(str(row,key));
            if(!same)changes.add(key.equals("enabled")?(bool(value)?"启用状态":"停用状态"):FIELDS.get(key));
        });
        return subject+(changes.isEmpty()?"，已保存资料":" · "+String.join("、",changes)+"已更新");
    }

    private static String edition(Map<String,Object> record,String key){
        return "《"+str(record,key)+"》"+(record.get("version")==null?"":"第 "+record.get("version")+" 版");
    }

    // 直接复用管理员工作台的业务数据，避免每一条历史日志单独查询数据库。
    static void describe(List<Map<String,Object>> logs,Map<String,Object> workspace){
        var indexes=new HashMap<String,Map<String,Map<String,Object>>>();
        for(var entry:logs){
            String action=str(entry,"action"), id=str(entry,"target");
            var lookup=new Lookup(workspace,indexes,id);
            String detail=str(entry,"detail");
            for(String verb:List.of("新增","更新","启用","停用")){
                if(!action.startsWith(verb))continue;
                String kind=action.substring(verb.length());
                if(!ENTITIES.containsKey(kind))break;
                entry.put("action",verb+ENTITIES.get(kind));
                if(detail.isBlank())detail=lookup.managed(kind);
                break;
            }
            if(detail.isBlank())detail=lookup.describe(action);
            entry.put("detail",detail.isBlank()?"未保留更多操作信息":detail);
        }
    }

    private record Lookup(Map<String,Object> workspace,Map<String,Map<String,Map<String,Object>>> indexes,String id){
        @SuppressWarnings("unchecked")
        Map<String,Object> find(String collection){
            var index=indexes.computeIfAbsent(collection,key->{
                var result=new HashMap<String,Map<String,Object>>();
                var rows=(List<Map<String,Object>>)workspace.getOrDefault(key,List.of());
                for(var row:rows)result.put(str(row,"id"),row);
                return result;
            });
            return index.getOrDefault(id,Map.of());
        }
        @SuppressWarnings("unchecked")
        Map<String,Object> snapshot(Map<String,Object> row,String key){
            return row.get(key) instanceof Map<?,?> data?(Map<String,Object>)data:Map.of();
        }
        String managed(String kind){
            var row=find(switch(kind){case "types"->"examTypes";case "登录页海报"->"loginBanners";default->kind;});
            if(row.isEmpty())return "原"+ENTITIES.get(kind)+"资料不可用";
            return switch(kind){
                case "users" -> "账号「"+str(row,"name")+"」";
                case "schedules" -> str(row,"date")+" "+str(row,"start")+"–"+str(row,"end")+" 的体检排班";
                case "rules" -> edition(row,"name");
                case "banners","登录页海报" -> "《"+str(row,"title")+str(row,"secondLine")+"》";
                default -> str(row,"name");
            };
        }
        String submission(){
            var row=find("submissions");
            var survey=snapshot(row,"surveySnapshot");
            if(str(survey,"title").isBlank())return "历史问卷答卷，未保留标题";
            return edition(survey,"title")+"的答卷";
        }
        String appointment(){
            var row=find("appointments");
            var guide=snapshot(row,"guide");
            String slot=(str(guide,"date")+" "+str(guide,"start")+" "+str(guide,"typeName")).trim();
            String number=str(row,"appointmentNumber");
            if(slot.isBlank())slot="体检预约";
            return number.matches("[0-9]{14}")?slot+" · 预约号 "+number:slot;
        }
        String consultation(String event){
            String time=str(find("consultations"),"createdAt");
            return (time.isEmpty()?"问诊":time+" 发起的问诊")+" · "+event;
        }
        String describe(String action){
            return switch(action){
                case "登录系统" -> {
                    String role=str(find("users"),"role");
                    yield "登录校园健康平台"+(role.isEmpty()?"":"（账号当前身份为"+role+"）");
                }
                case "注册学生账号" -> "完成学生账号注册";
                case "修改密码" -> "修改本人登录密码，原登录会话已失效";
                case "重置账号密码" -> managed("users")+"，下次登录须修改密码";
                case "调整登录账号与角色" -> managed("users")+"，调整登录信息与角色";
                case "修改个人资料" -> "保存本人个人资料";
                case "登记健康自我记录" -> "在个人资料中添加一条健康自我记录";
                case "提交健康问卷" -> "提交"+submission();
                case "通过问卷审核" -> "审核通过"+submission();
                case "退回问卷" -> "退回"+submission()+"，允许重新填写";
                case "保存问卷草稿","关闭问卷" -> survey();
                case "生成校园公告海报（未启用）" -> "创建校园公告"+managed("banners")+"，暂未展示";
                case "上传活动海报" -> "上传一张海报图片到素材库";
                case "学生体检报到","确认体检到场","拒绝体检预约","确认体检预约","提交体检预约","改期体检预约","取消体检预约","暂存体检登记","提交体检分项","退回体检分项","录入体检结果并归档" -> appointment();
                case "医生签到" -> "开始当次在校接诊";
                case "更新接诊安排" -> "更新本次在校接诊信息";
                case "医生签退" -> "结束当次在校接诊";
                case "发起健康问诊" -> consultation("提交问诊申请");
                case "带体检报告发起问诊" -> consultation("关联本人体检报告");
                case "接诊" -> consultation("医生开始接诊");
                case "撤销问诊" -> consultation("撤回问诊申请");
                case "发送问诊回复" -> consultation("发送一条消息");
                case "结束问诊并归档" -> consultation("完成接诊并保存病历");
                case "开启AI候诊" -> consultation("启用智能候诊助手");
                case "关闭AI候诊" -> consultation("停用智能候诊助手");
                case "AI生成候诊回复" -> consultation("生成智能候诊回复");
                case "AI生成问诊摘要" -> consultation("生成问诊摘要草稿");
                case "AI生成评估解读" -> "为已有健康评估生成辅助解读";
                case "保存院外转诊建议" -> {
                    String hospital=str(snapshot(find("referrals"),"hospitalSnapshot"),"name");
                    yield hospital.isBlank()?"将转诊建议写入学生健康档案":"保存转诊建议，建议就诊机构为"+hospital;
                }
                case "安装多轮模拟问诊资料","初始化六位组员测试资料","安装校园服务流程模拟资料","安装课程模拟问卷与评估","补全科室服务与未来排班" -> "系统首次载入对应的预置资料";
                default -> action.startsWith("发布问卷 V")?survey():"";
            };
        }
        String survey(){
            var row=find("surveys");
            return row.isEmpty()?"历史问卷，未保留标题":edition(row,"title");
        }
    }
}
