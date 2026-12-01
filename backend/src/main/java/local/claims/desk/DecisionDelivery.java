package local.claims.desk;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@EnableScheduling
@ConditionalOnProperty(name="desk.kafka.enabled",havingValue="true",matchIfMissing=true)
class DecisionDelivery {
    static final String TOPIC="claims.decisions.v1";
    record Event(UUID id,UUID claimId,long version,String outcome,Instant occurredAt) {}
    private final JdbcTemplate db;
    private final KafkaTemplate<String,String> kafka;
    private final ObjectMapper mapper;
    private final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(getClass());

    DecisionDelivery(JdbcTemplate db,KafkaTemplate<String,String> kafka,ObjectMapper mapper) {
        this.db=db; this.kafka=kafka; this.mapper=mapper;
    }

    @Scheduled(fixedDelayString="${desk.publish-delay:1500}")
    void publish() {
        var pending=db.query("select * from decision_event where sent=false order by occurred_at limit 25",
            (rs,n)->new Event(rs.getObject("id",UUID.class),rs.getObject("claim_id",UUID.class),
                rs.getLong("claim_version"),rs.getString("outcome"),rs.getTimestamp("occurred_at").toInstant()));
        for (var e : pending) {
            try {
                kafka.send(TOPIC,e.claimId().toString(),mapper.writeValueAsString(e)).get(5,TimeUnit.SECONDS);
                db.update("update decision_event set sent=true where id=?",e.id());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception failure) {
                log.warn("Decision {} remains pending ({})",e.id(),failure.getClass().getSimpleName());
                return;
            }
        }
    }

    @KafkaListener(topics=TOPIC,groupId="claims-desk-notices")
    void consume(String json) {
        var e=mapper.readValue(json,Event.class);
        // The primary key identifies one delivery even after an offset or producer retry.
        db.update("""
            merge into claim_notice n using
              (select id,claim_id from decision_event where id=? and claim_id=? and claim_version=? and outcome=?) e
            on n.id=e.id when not matched then insert (id,claim_id) values(e.id,e.claim_id)
            """,e.id(),e.claimId(),e.version(),e.outcome());
    }
}
