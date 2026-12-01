package local.claims.desk;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Entity
class Claim {
    @Id UUID id;
    @Version Long version;
    String claimant, assignee, market, currency, kind, description, status, reason;
    LocalDate incidentDate;
    Instant createdAt, closedAt;
    @Column(precision=16, scale=2) BigDecimal amount, reserve, settlement;
    UUID questionId;
}

@Entity
class ClaimEntry {
    @Id UUID id;
    UUID claimId, questionId;
    long position;
    String action, actor, detail;
    Instant occurredAt;
}
