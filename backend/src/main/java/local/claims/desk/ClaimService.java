package local.claims.desk;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class ClaimService {
    static final Map<String,String> MARKETS = Map.of("MY","MYR","SG","SGD","AU","AUD","NZ","NZD","HK","HKD","TH","THB");
    record Intake(@NotNull @Pattern(regexp="MOTOR|PROPERTY") String kind, @NotBlank String market,
                  @NotNull @PastOrPresent LocalDate incidentDate, @NotBlank @Size(max=1500) String description,
                  @NotNull @DecimalMin("0.01") @Digits(integer=14,fraction=2) BigDecimal amount) {}
    record Summary(UUID id, String reference, String kind, String market, String currency, String status,
                   String claimant, String assignee, Instant createdAt, BigDecimal amount, long version) {}
    record Entry(String action, String actor, String detail, Instant occurredAt, UUID questionId) {}
    record Detail(Summary claim, String description, LocalDate incidentDate, BigDecimal reserve,
                  UUID questionId, String reason, BigDecimal settlement, List<Entry> timeline, boolean notified) {}
    private final ClaimStore claims;
    private final Entries entries;
    private final org.springframework.jdbc.core.JdbcTemplate db;
    ClaimService(ClaimStore claims, Entries entries, org.springframework.jdbc.core.JdbcTemplate db) {
        this.claims=claims; this.entries=entries; this.db=db;
    }

    Detail submit(String owner, Intake input) {
        var currency = MARKETS.get(input.market());
        if (currency == null) throw error(HttpStatus.BAD_REQUEST,"Choose a listed market.");
        var c = new Claim();
        c.id=UUID.randomUUID(); c.claimant=owner; c.market=input.market(); c.currency=currency;
        c.kind=input.kind(); c.description=input.description().strip(); c.incidentDate=input.incidentDate();
        c.amount=input.amount(); c.status="SUBMITTED"; c.createdAt=Instant.now();
        c=claims.saveAndFlush(c);
        append(c, owner, "SUBMITTED", "Incident reported.", null);
        return detail(c,false);
    }

    List<Summary> mine(String owner) {
        return claims.findByClaimantOrderByCreatedAtDesc(owner).stream().map(this::summary).toList();
    }

    Detail read(UUID id,String user,boolean staff) {
        var c=claims.findById(id).orElseThrow(ClaimService::missing);
        if (!staff && !c.claimant.equals(user)) throw missing();
        return detail(c,staff);
    }

    List<Summary> queue() {
        return claims.findAllByOrderByCreatedAtAsc().stream().map(this::summary).toList();
    }

    Claim lock(UUID id) { return claims.forUpdate(id).orElseThrow(ClaimService::missing); }
    void flush() { claims.flush(); }

    Summary summary(Claim c) {
        return new Summary(c.id,"CD-"+c.id.toString().substring(0,8).toUpperCase(Locale.ROOT),
            c.kind,c.market,c.currency,c.status,c.claimant,c.assignee,c.createdAt,c.amount,c.version);
    }

    Detail detail(Claim c,boolean staff) {
        var history=entries.findByClaimIdOrderByPositionAsc(c.id).stream()
            .map(e->new Entry(e.action,e.actor,e.detail,e.occurredAt,e.questionId)).toList();
        return new Detail(summary(c),c.description,c.incidentDate,staff ? c.reserve : null,
            c.questionId,c.reason,c.settlement,history,c.closedAt!=null && Boolean.TRUE.equals(db.queryForObject(
                "select exists(select 1 from claim_notice where claim_id=?)",Boolean.class,c.id)));
    }

    void append(Claim c,String actor,String action,String detail,UUID question) {
        var entry=new ClaimEntry();
        entry.id=UUID.randomUUID(); entry.claimId=c.id; entry.position=c.version; entry.actor=actor;
        entry.action=action; entry.detail=detail; entry.questionId=question; entry.occurredAt=Instant.now();
        entries.saveAndFlush(entry);
    }
    static ResponseStatusException missing() { return error(HttpStatus.NOT_FOUND,"Claim not found."); }
    static ResponseStatusException error(HttpStatus status,String message) { return new ResponseStatusException(status,message); }
}
