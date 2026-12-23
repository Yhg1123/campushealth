// 【后端】【健康食谱】只接收固定饮食偏好，核对模型返回的三餐和常见忌口关键词。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;

// 【后端】【AI 定制三餐】限制可提交的偏好并校验模型返回的菜品、食材和步骤。
record MealPlan(String scene, String taste, List<String> avoid) {
    static final String KIND = "三餐食谱";
    static final String INSTRUCTION = """
        你是校园三餐搭配助手。根据 scene 用餐场景、taste 口味和 avoid 忌口，为一人设计一天的中文食谱。
        使用学生容易买到的常见食材，三餐不同，注意主食、蔬果和蛋白质来源的搭配。避开所有忌口及其制品，
        调味料也要考虑，不在文字中提及这些食材。不要承诺过敏安全，不解读健康状况，不提供治疗或用药建议。
        校园食堂给出常见窗口可以点到的菜和点餐方法，自己做饭则给出简单可行的烹饪步骤。
        只返回合法 JSON 对象，键为 breakfast、lunch、dinner。三个值都是以下结构的对象：
        {"name":"菜名或套餐名","ingredients":["食材或菜品名及一人份量"],"steps":["点餐或做法步骤"]}
        每餐名称不超过30字，列出2到8项食材或菜品并标明份量，步骤1到4条，每条不超过60字。只使用纯文本。
        """;
    private static final Map<String, List<String>> AVOID = Map.of(
        "牛奶", List.of("奶", "乳酪", "乳清", "乳粉", "黄油", "芝士", "干酪"),
        "鸡蛋", List.of("鸡蛋", "蛋黄", "蛋清", "蛋液", "蛋羹", "蛋饼", "蛋花", "煎蛋", "炒蛋", "蒸蛋", "水煮蛋", "茶叶蛋", "荷包蛋", "蛋炒饭", "蛋卷", "蛋糕"),
        "花生", List.of("花生", "落花生", "花仁"),
        "坚果", List.of("坚果", "核桃", "杏仁", "巴旦木", "腰果", "榛子", "松子", "开心果", "夏威夷果"),
        "大豆", List.of("大豆", "黄豆", "毛豆", "豆腐", "豆浆", "豆奶", "豆干", "腐竹", "酱油", "生抽", "老抽", "豆皮", "豆豉"),
        "小麦", List.of("小麦", "面粉", "面包", "面条", "全麦", "馒头", "包子", "饺子", "面筋", "烙饼", "拉面"),
        "鱼虾", List.of("鱼", "虾", "海鲜"),
        "猪肉", List.of("猪", "培根", "火腿", "里脊", "排骨", "五花肉", "肉松", "肉末", "香肠"),
        "牛羊肉", List.of("牛肉", "牛腩", "牛排", "肥牛", "牛柳", "羊肉", "羊排", "肥羊")
    );

    // 【后端】 【健康食谱】只接受固定的用餐场景、口味和忌口选项。
    static MealPlan from(Map<String,Object> input) {
        if (!input.keySet().equals(Set.of("scene", "taste", "avoid"))
                || !(input.get("scene") instanceof String scene) || !Set.of("校园食堂", "自己做饭").contains(scene)
                || !(input.get("taste") instanceof String taste) || !Set.of("家常", "清淡", "微辣").contains(taste)
                || !(input.get("avoid") instanceof List<?> items) || items.size() > AVOID.size())
            throw new ApiException(400, "请选择有效的用餐场景、口味和忌口。");
        var avoid = new ArrayList<String>();
        for (Object item : items) {
            if (!(item instanceof String food) || !AVOID.containsKey(food) || avoid.contains(food))
                throw new ApiException(400, "请重新选择忌口食材。");
            avoid.add(food);
        }
        return new MealPlan(scene, taste, List.copyOf(avoid));
    }

    Map<String,Object> read(ObjectMapper json, String answer) {
        Object value;
        try { value = json.readValue(answer, Object.class); }
        catch (IOException e) { throw incomplete(); }
        if (!(value instanceof Map<?,?> data)) throw incomplete();
        var meals = new LinkedHashMap<String,Object>();
        var names = new HashSet<String>();
        for (String key : List.of("breakfast", "lunch", "dinner")) {
            if (!(data.get(key) instanceof Map<?,?> meal)) throw incomplete();
            String name = text(meal.get("name"), 40);
            if (!names.add(name)) throw incomplete();
            meals.put(key, Map.of("name", name, "ingredients", lines(meal.get("ingredients"), 2, 8),
                                  "steps", lines(meal.get("steps"), 1, 4)));
        }
        return meals;
    }

    private List<String> lines(Object value, int min, int max) {
        if (!(value instanceof List<?> list) || list.size() < min || list.size() > max) throw incomplete();
        return list.stream().map(item -> text(item, 100)).toList();
    }

    private String text(Object value, int max) {
        if (!(value instanceof String s) || s.isBlank() || s.length() > max) throw incomplete();
        String compact = s.replaceAll("[\\s\\p{Z}]+", "");
        for (String food : avoid)
            if (AVOID.get(food).stream().anyMatch(compact::contains))
                throw new ApiException(502, "这份搭配可能含有你勾选的忌口食材，已停止展示，请重新生成。");
        return s.strip();
    }

    private static ApiException incomplete() {
        return new ApiException(502, "AI 返回的三餐食谱不完整，请重新生成。");
    }
}
