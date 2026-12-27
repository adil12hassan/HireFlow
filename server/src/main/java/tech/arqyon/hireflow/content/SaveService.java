package tech.arqyon.hireflow.content;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.content.ContentDtos.MySavesResponse;
import tech.arqyon.hireflow.content.ContentDtos.SaveRequest;
import tech.arqyon.hireflow.content.ContentDtos.SaveResponse;
import tech.arqyon.hireflow.content.ContentDtos.SavedJobSummary;
import tech.arqyon.hireflow.content.ContentDtos.SavedPostSummary;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.Job;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

/**
 * Saved posts and jobs. The saves table has no primary key (two
 * partial unique indexes), so rows use plain SQL like follows.
 * Saving twice is idempotent: 201 first time, 200 after that.
 */
@Service
public class SaveService {

    /** A save plus whether this call created it. */
    public record SaveResult(SaveResponse save, boolean created) {
    }

    private record SaveRow(UUID postId, UUID jobId, Instant createdAt) {
    }

    private final JdbcTemplate jdbc;
    private final PostRepository posts;
    private final JobRepository jobs;
    private final ProfileRepository profiles;
    private final BlockRepository blocks;
    private final ConnectionRepository connections;

    public SaveService(JdbcTemplate jdbc, PostRepository posts,
                       JobRepository jobs, ProfileRepository profiles,
                       BlockRepository blocks,
                       ConnectionRepository connections) {
        this.jdbc = jdbc;
        this.posts = posts;
        this.jobs = jobs;
        this.profiles = profiles;
        this.blocks = blocks;
        this.connections = connections;
    }

    @Transactional
    public SaveResult save(UUID userId, SaveRequest request) {
        boolean hasPost = request.postId() != null;
        boolean hasJob = request.jobId() != null;
        if (hasPost == hasJob) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_target",
                "Save exactly one post or one job.");
        }
        ContentSupport.requireProfile(profiles, userId);
        Post post = null;
        Job job = null;
        if (hasPost) {
            post = ContentSupport.requireVisible(userId, request.postId(),
                posts, blocks, connections);
        } else {
            job = jobs.findById(request.jobId())
                .filter(j -> j.isOpenAndUnexpired(Instant.now())
                    || userId.equals(j.getPostedBy()))
                .orElseThrow(() -> ApiException.notFound("Job"));
        }
        SaveRow existing = findSave(userId, request.postId(),
            request.jobId());
        if (existing != null) {
            return new SaveResult(response(post, job,
                existing.createdAt()), false);
        }
        Instant now = Instant.now();
        jdbc.update("""
            insert into saves (profile_id, post_id, job_id, created_at)
            values (?, ?, ?, ?)
            """, userId, request.postId(), request.jobId(),
            Timestamp.from(now));
        return new SaveResult(response(post, job, now), true);
    }

    @Transactional
    public void unsavePost(UUID userId, UUID postId) {
        ContentSupport.requireProfile(profiles, userId);
        jdbc.update("delete from saves where profile_id = ? and post_id = ?",
            userId, postId);
    }

    @Transactional
    public void unsaveJob(UUID userId, UUID jobId) {
        ContentSupport.requireProfile(profiles, userId);
        jdbc.update("delete from saves where profile_id = ? and job_id = ?",
            userId, jobId);
    }

    /** Saved posts and jobs, newest first. Hidden posts are excluded. */
    @Transactional(readOnly = true)
    public MySavesResponse mySaves(UUID userId) {
        ContentSupport.requireProfile(profiles, userId);
        List<SaveRow> rows = jdbc.query("""
            select post_id, job_id, created_at from saves
            where profile_id = ? order by created_at desc
            """, (rs, row) -> new SaveRow(
                rs.getObject("post_id", UUID.class),
                rs.getObject("job_id", UUID.class),
                rs.getTimestamp("created_at").toInstant()), userId);
        Map<UUID, Post> postById = new HashMap<>();
        posts.findAllById(rows.stream().map(SaveRow::postId)
            .filter(id -> id != null).toList())
            .forEach(p -> postById.put(p.getId(), p));
        Map<UUID, Job> jobById = new HashMap<>();
        jobs.findAllById(rows.stream().map(SaveRow::jobId)
            .filter(id -> id != null).toList())
            .forEach(j -> jobById.put(j.getId(), j));
        List<SavedPostSummary> savedPosts = new ArrayList<>();
        List<SavedJobSummary> savedJobs = new ArrayList<>();
        for (SaveRow row : rows) {
            if (row.postId() != null) {
                Post post = postById.get(row.postId());
                if (post != null && ContentSupport.isVisible(userId, post,
                        blocks, connections)) {
                    savedPosts.add(
                        SavedPostSummary.from(post, row.createdAt()));
                }
            } else {
                Job job = jobById.get(row.jobId());
                if (job != null) {
                    savedJobs.add(
                        SavedJobSummary.from(job, row.createdAt()));
                }
            }
        }
        return new MySavesResponse(savedPosts, savedJobs);
    }

    private SaveRow findSave(UUID userId, UUID postId, UUID jobId) {
        List<SaveRow> rows = jdbc.query("""
            select post_id, job_id, created_at from saves
            where profile_id = ?
              and post_id is not distinct from ?
              and job_id is not distinct from ?
            """, (rs, row) -> new SaveRow(
                rs.getObject("post_id", UUID.class),
                rs.getObject("job_id", UUID.class),
                rs.getTimestamp("created_at").toInstant()),
            userId, postId, jobId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private SaveResponse response(Post post, Job job, Instant savedAt) {
        return new SaveResponse(
            post == null ? null : SavedPostSummary.from(post, savedAt),
            job == null ? null : SavedJobSummary.from(job, savedAt),
            savedAt);
    }
}
