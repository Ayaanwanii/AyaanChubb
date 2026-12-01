package local.claims.desk;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class Workflow {
    record Version(@NotNull @PositiveOrZero Long version) {}
    record Assessment(@NotNull @PositiveOrZero Long version, @NotNull @PositiveOrZero @Digits(integer=14,fraction=2) BigDecimal reserve) {}
    record Message(@NotNull @PositiveOrZero Long version, @NotBlank @Size(max=1000) String text) {}
    record Decision(@NotNull @PositiveOrZero Long version, @NotBlank @Pattern(regexp="SETTLED|REJECTED") String outcome,
                    @NotBlank @Size(max=1000) String reason, @Positive @Digits(integer=14,fraction=2) BigDecimal settlement) {}
    private final ClaimService service;
    private final JdbcTemplate db;
    Workflow(ClaimService service,JdbcTemplate db) { this.service=service; this.db=db; }

    ClaimService.Detail pickup(UUID id,String actor,Version input) {
        var c=load(id);
        check(c,input.version(),"SUBMITTED");
        c.assignee=actor; c.status="IN_REVIEW";
        return save(c,actor,"PICKED_UP","Review started.",null,true);
    }

    ClaimService.Detail assess(UUID id,String actor,Assessment input) {
        var c=review(id,actor,input.version());
        if (c.reserve!=null && c.reserve.compareTo(input.reserve())==0) return service.detail(c,true);
        c.reserve=input.reserve();
        return save(c,actor,"ASSESSED","Assessment updated.",null,true);
    }

    ClaimService.Detail ask(UUID id,String actor,Message input) {
        var c=review(id,actor,input.version());
        c.questionId=UUID.randomUUID(); c.status="AWAITING_INFORMATION";
        return save(c,actor,"QUESTION",input.text().strip(),c.questionId,true);
    }

    ClaimService.Detail reply(UUID id,UUID question,String actor,Message input) {
        var c=load(id);
        if (!actor.equals(c.claimant)) throw ClaimService.missing();
        check(c,input.version(),"AWAITING_INFORMATION");
        if (!question.equals(c.questionId)) throw ClaimService.error(HttpStatus.CONFLICT,"That question is closed.");
        c.questionId=null; c.status="IN_REVIEW";
        return save(c,actor,"REPLY",input.text().strip(),question,false);
    }

    ClaimService.Detail decide(UUID id,String actor,Decision input) {
        var c=review(id,actor,input.version());
        if (input.outcome().equals("SETTLED") != (input.settlement()!=null))
            throw ClaimService.error(HttpStatus.BAD_REQUEST,"Only a settlement needs a payment amount.");
        c.status=input.outcome(); c.reason=input.reason().strip(); c.settlement=input.settlement(); c.closedAt=Instant.now();
        var result=save(c,actor,c.status,c.reason,null,true);
        db.update("insert into decision_event(id, claim_id, claim_version, outcome, occurred_at) values(?,?,?,?,?)",
            UUID.randomUUID(),c.id,c.version,c.status,c.closedAt);
        return result;
    }

    private Claim load(UUID id) { return service.lock(id); }
    private Claim review(UUID id,String actor,long version) {
        var c=load(id);
        if (!actor.equals(c.assignee)) throw ClaimService.error(HttpStatus.FORBIDDEN,"Only the assigned officer can do this.");
        check(c,version,"IN_REVIEW"); return c;
    }
    private void check(Claim c,long version,String required) {
        if (c.version!=version || !required.equals(c.status))
            throw ClaimService.error(HttpStatus.CONFLICT,"This claim changed. Refresh to see its current state.");
    }
    private ClaimService.Detail save(Claim c,String actor,String action,String text,UUID question,boolean staff) {
        service.flush();
        service.append(c,actor,action,text,question);
        return service.detail(c,staff);
    }
}
