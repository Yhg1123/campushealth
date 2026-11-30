package cn.campushealth;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    final AiService ai;
    public AiController(AiService ai){this.ai=ai;}
    @GetMapping("/status") public Object status(){return ai.status();}
    @PostMapping("/consultations/{id}/draft") public Object draft(@RequestAttribute Actor actor,@PathVariable String id){return ai.draft(actor,id);}
    @PostMapping("/assessments/{id}/explanation") public Object explain(@RequestAttribute Actor actor,@PathVariable String id){return ai.explain(actor,id);}
}
