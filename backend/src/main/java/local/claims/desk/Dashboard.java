package local.claims.desk;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/dashboard")
class Dashboard {
    record CurrencyRow(String market,String currency,BigDecimal reserve,long unestimated) {}
    record Metrics(Instant asOf,long open,long unassigned,Map<String,Long> byOfficer,
                   Map<String,Long> byStatus,long settled,long rejected,List<CurrencyRow> exposure) {}
    private static final String OPEN = "status in ('SUBMITTED','IN_REVIEW','AWAITING_INFORMATION')";
    private final JdbcTemplate db;
    Dashboard(JdbcTemplate db) { this.db=db; }

    @GetMapping
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Metrics metrics() {
        var now=Instant.now();
        var statuses=new TreeMap<String,Long>(Map.of("SUBMITTED",0L,"IN_REVIEW",0L,"AWAITING_INFORMATION",0L));
        db.query("select status,count(*) from claim where "+OPEN+" group by status",
            rs -> { statuses.put(rs.getString(1),rs.getLong(2)); });
        var officers=new TreeMap<String,Long>(Map.of("mira",0L,"lee",0L));
        db.query("select assignee,count(*) from claim where "+OPEN+" and assignee is not null group by assignee",
            rs -> { officers.put(rs.getString(1),rs.getLong(2)); });
        var closures=new HashMap<String,Long>();
        db.query("select status,count(*) from claim where closed_at between ? and ? group by status",
            rs -> { closures.put(rs.getString(1),rs.getLong(2)); },now.minus(Duration.ofDays(7)),now);
        var exposure=db.query("select market,currency,coalesce(sum(reserve),0),count(*)-count(reserve) from claim where "
            +OPEN+" group by market,currency order by market,currency",
            (rs,row)->new CurrencyRow(rs.getString(1),rs.getString(2),rs.getBigDecimal(3),rs.getLong(4)));
        long open=statuses.values().stream().mapToLong(Long::longValue).sum();
        return new Metrics(now,open,statuses.get("SUBMITTED"),officers,statuses,
            closures.getOrDefault("SETTLED",0L),closures.getOrDefault("REJECTED",0L),exposure);
    }
}
