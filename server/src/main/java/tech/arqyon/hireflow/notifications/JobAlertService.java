package tech.arqyon.hireflow.notifications;

import java.sql.Array;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.notifications.NotificationDtos.JobAlertRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.JobAlertResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saved job-search alerts. Plain SQL because query is jsonb and
 * channels is a Postgres text array; an entity mapping for the array
 * would risk startup validation for no benefit. The runner that
 * executes alerts on schedule is a later section.
 */
@Service
public class JobAlertService {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final JdbcTemplate jdbc;
    private final ProfileRepository profiles;

    public JobAlertService(JdbcTemplate jdbc,
                           ProfileRepository profiles) {
        this.jdbc = jdbc;
        this.profiles = profiles;
    }

    @Transactional
    public JobAlertResponse create(UUID userId, JobAlertRequest request) {
        requireProfile(userId);
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into job_alerts
                (id, profile_id, query, frequency, channels)
            values (?, ?, ?::jsonb, ?, ?::text[])
            """, id, userId, queryText(request), request.frequency(),
            arrayLiteral(request));
        return requireOwn(userId, id);
    }

    @Transactional(readOnly = true)
    public List<JobAlertResponse> myAlerts(UUID userId) {
        requireProfile(userId);
        return jdbc.query("""
            select id, query::text as query, frequency, channels,
                   last_run_at, created_at
            from job_alerts where profile_id = ?
            order by created_at desc
            """, this::mapRow, userId);
    }

    @Transactional
    public JobAlertResponse update(UUID userId, UUID alertId,
                                   JobAlertRequest request) {
        requireProfile(userId);
        int changed = jdbc.update("""
            update job_alerts
            set query = ?::jsonb, frequency = ?, channels = ?::text[]
            where id = ? and profile_id = ?
            """, queryText(request), request.frequency(),
            arrayLiteral(request), alertId, userId);
        if (changed == 0) {
            throw ApiException.notFound("Job alert");
        }
        return requireOwn(userId, alertId);
    }

    @Transactional
    public void delete(UUID userId, UUID alertId) {
        requireProfile(userId);
        int changed = jdbc.update(
            "delete from job_alerts where id = ? and profile_id = ?",
            alertId, userId);
        if (changed == 0) {
            throw ApiException.notFound("Job alert");
        }
    }

    private JobAlertResponse requireOwn(UUID userId, UUID alertId) {
        List<JobAlertResponse> rows = jdbc.query("""
            select id, query::text as query, frequency, channels,
                   last_run_at, created_at
            from job_alerts where id = ? and profile_id = ?
            """, this::mapRow, alertId, userId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Job alert");
        }
        return rows.get(0);
    }

    private JobAlertResponse mapRow(java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {
        Array channels = rs.getArray("channels");
        List<String> channelList = channels == null ? List.of()
            : List.of((String[]) channels.getArray());
        Timestamp lastRun = rs.getTimestamp("last_run_at");
        return new JobAlertResponse(
            rs.getObject("id", UUID.class),
            MAPPER.readTree(rs.getString("query")),
            rs.getString("frequency"),
            channelList,
            lastRun == null ? null : lastRun.toInstant(),
            rs.getTimestamp("created_at").toInstant());
    }

    private String queryText(JobAlertRequest request) {
        if (!request.query().isObject()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_query", "Alert query must be a JSON object.");
        }
        return MAPPER.writeValueAsString(request.query());
    }

    private String arrayLiteral(JobAlertRequest request) {
        List<String> channels = request.channels() == null
            || request.channels().isEmpty()
            ? List.of("in_app", "email")
            : request.channels().stream().distinct().toList();
        return "{" + String.join(",", channels) + "}";
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }
}
