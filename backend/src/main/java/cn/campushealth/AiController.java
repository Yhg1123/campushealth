// 【后端】【智能候诊】提供候诊进度、医生在线状态、智能摘要草稿和评估解读接口。
package cn.campushealth;

import org.springframework.web.bind.annotation.*;

// 【后端】功能模块 · DeepSeek辅助问诊与转诊功能完善
@RestController
@RequestMapping("/api/ai")
public class AiController {
    final AiService ai;final ConsultationAssistant assistant;final DoctorPresence presence;final AssistantProgress progress;
    public AiController(AiService ai,ConsultationAssistant assistant,DoctorPresence presence,AssistantProgress progress){this.ai=ai;this.assistant=assistant;this.presence=presence;this.progress=progress;}
    @GetMapping("/consultations/{id}/progress") public Object progress(@RequestAttribute Actor actor,@PathVariable String id){return progress.view(actor,id);}
    @PutMapping("/doctor-presence") public Object presence(@RequestAttribute Actor actor,@RequestBody java.util.Map<String,Object> body){return presence.heartbeat(actor,body);}
    @PutMapping("/consultations/{id}/assistant") public Object configure(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody java.util.Map<String,Object> body){return assistant.configure(actor,id,body);}
    @PostMapping("/consultations/{id}/assistant/retry") public Object retry(@RequestAttribute Actor actor,@PathVariable String id){return assistant.retry(actor,id);}
    // 【后端】【健康食谱】学生按本次选择的偏好定制三餐。
    @PostMapping("/recipes") public Object recipes(@RequestAttribute Actor actor,@RequestBody java.util.Map<String,Object> input){return ai.recipes(actor,input);}
    @GetMapping("/status") public Object status(){return ai.status();}
    @PostMapping("/consultations/{id}/draft") public Object draft(@RequestAttribute Actor actor,@PathVariable String id){return ai.draft(actor,id);}
    @PostMapping("/assessments/{id}/explanation") public Object explain(@RequestAttribute Actor actor,@PathVariable String id){return ai.explain(actor,id);}
}
