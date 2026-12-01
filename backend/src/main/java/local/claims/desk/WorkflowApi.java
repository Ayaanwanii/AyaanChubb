package local.claims.desk;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class WorkflowApi {
    private final Workflow workflow;
    private final ClaimService claims;
    WorkflowApi(Workflow workflow,ClaimService claims) { this.workflow=workflow; this.claims=claims; }

    @GetMapping("/staff/claims")
    List<ClaimService.Summary> queue() {
        return claims.queue();
    }
    @PostMapping("/staff/claims/{id}/pickup")
    ClaimService.Detail pickup(@PathVariable UUID id, Authentication a,@Valid @RequestBody Workflow.Version input) {
        return workflow.pickup(id,a.getName(),input);
    }
    @PutMapping("/staff/claims/{id}/assessment")
    ClaimService.Detail assess(@PathVariable UUID id, Authentication a,@Valid @RequestBody Workflow.Assessment input) {
        return workflow.assess(id,a.getName(),input);
    }
    @PostMapping("/staff/claims/{id}/questions")
    ClaimService.Detail ask(@PathVariable UUID id,Authentication a,@Valid @RequestBody Workflow.Message input) {
        return workflow.ask(id,a.getName(),input);
    }
    @PostMapping("/claims/{id}/questions/{question}/reply")
    ClaimService.Detail reply(@PathVariable UUID id,@PathVariable UUID question,Authentication a,@Valid @RequestBody Workflow.Message input) {
        ClaimApi.claimant(a); return workflow.reply(id,question,a.getName(),input);
    }
    @PostMapping("/staff/claims/{id}/decision")
    ClaimService.Detail decide(@PathVariable UUID id,Authentication a,@Valid @RequestBody Workflow.Decision input) {
        return workflow.decide(id,a.getName(),input);
    }
}
