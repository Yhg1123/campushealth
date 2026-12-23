// 【后端】【风险复核】生成复核、打开详情和处理任务的请求入口。
package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static cn.campushealth.Database.text;

@RestController
@RequestMapping("/api/risk-reviews")
public class RiskReviewController {
    private final RiskReviewService reviews;
    public RiskReviewController(RiskReviewService reviews) { this.reviews=reviews; }

    // 【后端】 【病情预测】学生可按本人最新资料发起评估，管理员可指定学生补评。
    @PostMapping
    public Object create(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body) {
        actor.require("student","admin");
        return reviews.generate(actor,text(body,"studentId",48),actor.role().equals("student")?"学生申请":"管理员发起","");
    }

    @GetMapping("/{id}")
    public Object detail(@RequestAttribute Actor actor,@PathVariable String id) {
        return reviews.detail(actor,id);
    }

    @PostMapping("/{id}")
    public Object process(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body) {
        reviews.process(actor,id,body);
        return BusinessController.ok();
    }
}
