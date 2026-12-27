package tech.arqyon.hireflow.notifications;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hourly job-alert runner. Due alerts match open, unexpired jobs
 * published since the last run against the saved keywords and
 * location, then notify through the normal preference-aware path.
 */
@Component
public class JobAlertRunner {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    record DueAlert(UUID id, UUID profileId, String query,
                    String frequency, Instant lastRunAt) {
    }

    private final JdbcTemplate jdbc;
    private final NotificationService notifications;

    public JobAlertRunner(JdbcTemplate jdbc,
                          NotificationService notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 3_600_000)
    public void runHourly() {
        runDue(Instant.now());
    }

    @Transactional
    public int runDue(Instant now) {
        List<DueAlert> due = jdbc.query("""
            select id, profile_id, query::text as query, frequency,
                   last_run_at
            from job_alerts
            where last_run_at is null
               or (frequency = 'daily'
                   and last_run_at <= ?::timestamptz
                       - interval '1 day')
               or (frequency = 'weekly'
                   and last_run_at <= ?::timestamptz
                       - interval '7 days')
            order by last_run_at nulls first
            limit 200
            """, (rs, row) -> new DueAlert(
                rs.getObject("id", UUID.class),
                rs.getObject("profile_id", UUID.class),
                rs.getString("query"), rs.getString("frequency"),
                instant(rs.getTimestamp("last_run_at"))),
            Timestamp.from(now), Timestamp.from(now));
        return processAlerts(due, now);
    }

    @Transactional
    public int processAlerts(List<DueAlert> alerts, Instant now) {
        int matches = 0;
        for (DueAlert alert : alerts) {
            JsonNode query = MAPPER.readTree(alert.query());
            String keywords = firstText(query, "keywords", "q",
                "query", "title");
            String location = firstText(query, "location");
            Instant since = alert.lastRunAt() == null
                ? now.minus(7, ChronoUnit.DAYS)
                : alert.lastRunAt();
            String keywordPattern = keywords == null ? "%"
                : "%" + escape(keywords) + "%";
            String locationPattern = location == null ? "%"
                : "%" + escape(location) + "%";
            List<UUID> jobIds = jdbc.queryForList("""
                select j.id from jobs j
                left join companies c
                  on c.id = j.company_id and c.deleted_at is null
                where j.status = 'open'
                  and (j.expires_at is null or j.expires_at > now())
                  and j.published_at > ?
                  and (j.title ilike ? escape '\\'
                       or j.description ilike ? escape '\\'
                       or c.name ilike ? escape '\\')
                  and coalesce(j.location, '') ilike ? escape '\\'
                order by j.published_at desc
                limit 20
                """, UUID.class, Timestamp.from(since),
                keywordPattern, keywordPattern, keywordPattern,
                locationPattern);
            for (UUID jobId : jobIds) {
                notifications.notify(alert.profileId(), "job_alert",
                    null, "job", jobId);
                matches++;
            }
            jdbc.update("""
                update job_alerts set last_run_at = ?
                where id = ?
                """, Timestamp.from(now), alert.id());
        }
        return matches;
    }

    private String firstText(JsonNode query, String... fields) {
        for (String field : fields) {
            JsonNode value = query.path(field);
            if (value.isString() && !value.asString().isBlank()) {
                return value.asString().trim();
            }
        }
        return null;
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%")
            .replace("_", "\\_");
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
