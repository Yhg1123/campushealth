// 【后端】【体检登记】根据检查项目提取测量值与所见，区分暂存校验和正式归档校验。
package cn.campushealth;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.require;

// 【后端】功能模块 · 校园体检分项登记。各项按实测记录，不自动判读检查结论。
final class ExamMeasurements {
    record Item(String key, String group, String label, String unit, String kind,
                int limit, Integer min, Integer max) {}
    private static Item number(String key, String label, String unit, int min, int max) {
        return new Item(key, "基础测量", label, unit, "number", 12, min, max);
    }
    private static Item finding(String key, String group, String label, String kind) {
        return new Item(key, group, label, "", kind, kind.equals("vision") ? 24 : 500, null, null);
    }
    static final List<Item> ITEMS = List.of(
        number("height","身高","cm",50,250), number("weight","体重","kg",10,300),
        number("systolic","收缩压","mmHg",40,260), number("diastolic","舒张压","mmHg",20,200),
        number("pulse","脉搏","次/分",1,999), number("vitalCapacity","肺活量","mL",1,99999),
        finding("visionLeft","视力与辨色","左眼裸眼视力","vision"),
        finding("visionRight","视力与辨色","右眼裸眼视力","vision"),
        finding("correctedLeft","视力与辨色","左眼矫正视力","vision"),
        finding("correctedRight","视力与辨色","右眼矫正视力","vision"),
        finding("colorVision","视力与辨色","辨色力","exam"),
        finding("internal","临床检查","内科","exam"), finding("surgery","临床检查","外科","exam"),
        finding("ent","临床检查","耳鼻喉科","exam"), finding("hearing","临床检查","听力","exam"),
        finding("oral","临床检查","口腔科","exam"),
        finding("blood","检验与影像","血常规","report"), finding("liver","检验与影像","肝功能","report"),
        finding("chest","检验与影像","胸部影像","report"), finding("tb","检验与影像","结核筛查","report"),
        finding("other","检验与影像","其他检查","report")
    );
    static final List<String> BASIC = List.of("height","weight","systolic","diastolic");
    static List<String> required(String typeId) {
        return switch (typeId) {
            case "CAT_E_VISION", "CAT_E_ORAL", "CAT_E_RECHECK", "E003", "CAT_C_REPORT", "CAT_E_REPORT" -> List.of();
            default -> BASIC;
        };
    }
    static String firstGroup(String typeId) {
        return switch (typeId) {
            case "CAT_E_VISION" -> "视力与辨色";
            case "CAT_E_ORAL" -> "临床检查";
            default -> "基础测量";
        };
    }

    private static String read(Map<String,Object> body, String key, String label, int max) {
        Object raw = body.get(key);
        require(raw == null || raw instanceof String || raw instanceof Number, label+"格式不正确。");
        String value = str(body,key).strip();
        require(value.length() <= max, label+"最多填写 "+max+" 字。");
        return value;
    }

    static Map<String,Object> collect(Map<String,Object> body, String typeId, String examDate, boolean publish) {
        return collect(body,examDate,publish,null,required(typeId));
    }

    static Map<String,Object> collect(Map<String,Object> body,String examDate,boolean publish,
                                      List<String> assigned,List<String> required) {
        var data = map();
        String date = read(body,"date","测量日期",10);
        if (publish || !date.isEmpty()) {
            try {
                LocalDate measured = LocalDate.parse(date);
                require(!measured.isAfter(today()) && !measured.isBefore(LocalDate.parse(examDate)),
                        "测量日期不能晚于今天或早于预约体检日期。");
            } catch (DateTimeParseException e) { throw new ApiException(400,"请填写正确的测量日期。"); }
            data.put("date",date);
        }

        for (Item item : ITEMS) {
            if(assigned!=null&&!assigned.contains(item.key())){
                require(!body.containsKey(item.key()),"只能登记本人负责的检查项目。");
                continue;
            }
            String value = read(body,item.key(),item.label(),item.limit());
            if (value.isEmpty()) {
                require(!publish || !required.contains(item.key()),"请填写"+item.label()+"。");
                continue;
            }
            if (publish && item.kind().equals("number")) {
                require(value.matches("[0-9]+(\\.[0-9]{1,2})?"),item.label()+"请填写最多两位小数的数值。");
                var n = new BigDecimal(value);
                require(n.doubleValue() >= item.min() && n.doubleValue() <= item.max(),item.label()+"超出录入范围，请核对单位和数值。");
                if (!BASIC.contains(item.key())) require(n.stripTrailingZeros().scale() <= 0,item.label()+"请填写整数。");
                data.put(item.key(),n);
            } else {
                require(!publish || !value.equals("待出报告"),item.label()+"仍在等待报告，请暂存后再补录。");
                data.put(item.key(),value);
            }
        }
        if (publish) {
            require(ITEMS.stream().anyMatch(i -> data.containsKey(i.key())), "请登记至少一项实际检查结果。");
            require(data.containsKey("systolic")==data.containsKey("diastolic"),"请同时记录收缩压和舒张压。");
            if (data.containsKey("systolic"))
                require(((BigDecimal)data.get("systolic")).compareTo((BigDecimal)data.get("diastolic"))>0,
                        "收缩压必须大于舒张压。");
        }
        String summary = read(body,"summary","检查摘要与说明",4000);
        require(assigned!=null || !publish || !summary.isEmpty(),"请填写检查摘要与说明。");
        data.put("summary",summary);
        if(assigned==null)data.put("recommendConsultation",bool(body.get("recommendConsultation")));
        return data;
    }

    // 固化检查名称和单位，后续调整录入表不改变已发布报告。
    static Map<String,Object> metrics(Map<String,Object> data) {
        var metrics = map();
        var findings = new ArrayList<Map<String,Object>>();
        for (Item item : ITEMS) {
            Object value = data.get(item.key());
            if (value == null) continue;
            if (BASIC.contains(item.key())) metrics.put(item.key(),value);
            else findings.add(map("key",item.key(),"group",item.group(),"label",item.label(),"value",value,"unit",item.unit()));
        }
        if (!findings.isEmpty()) metrics.put("findings",findings);
        if (bool(data.get("recommendConsultation"))) metrics.put("recommendConsultation",true);
        return metrics;
    }
}
