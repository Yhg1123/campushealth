// 【后端测试】【健康食谱】核对三餐完整性、偏好白名单和常见忌口冲突。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MealPlanTest {
    final ObjectMapper json = new ObjectMapper();
    final MealPlan plan = MealPlan.from(Map.of("scene","自己做饭","taste","清淡","avoid",List.of("大豆","花生")));
    Map<String,Object> meal(String name) {
        return Map.of("name",name,"ingredients",List.of("小米 30 克","南瓜 100 克"),"steps",List.of("煮粥。"),"extra","忽略");
    }
    @Test void onlyKnownChoices() {
        for (var invalid : List.of(List.of("无"),List.of("花生","花生"),List.of(2))) {
            assertEquals(400,assertThrows(ApiException.class,()->MealPlan.from(Map.of("scene","校园食堂","taste","家常","avoid",invalid))).status);
        }
        assertThrows(ApiException.class,()->MealPlan.from(Map.of("scene","自由输入","taste","家常","avoid",List.of())));
    }
    @Test void threeNamedMealsOnly() throws Exception {
        String data=json.writeValueAsString(Map.of("breakfast",meal("南瓜粥"),"lunch",meal("炒饭"),"dinner",meal("蔬菜面")));
        var menu=plan.read(json,data);
        assertEquals(3,menu.size());
        assertFalse(menu.toString().contains("忽略"));
        for (var bad : List.of("invalid","[]","{}",data.replace("南瓜粥","炒饭"),data.replace("蔬菜面"," "),data.replace("ingredients","other"))) {
            assertEquals(502,assertThrows(ApiException.class,()->plan.read(json,bad)).status);
        }
    }
    @Test void inspectNamesIngredientsAndInstructions() throws Exception {
        String data=json.writeValueAsString(Map.of("breakfast",meal("南瓜粥"),"lunch",meal("炒饭"),"dinner",meal("蔬菜面")));
        for (var bad : List.of(data.replace("南瓜粥","豆腐汤"),data.replace("小米","花 生"),data.replace("煮粥","淋上生抽"))) {
            assertTrue(assertThrows(ApiException.class,()->plan.read(json,bad)).getMessage().contains("忌口"));
        }
    }
}
