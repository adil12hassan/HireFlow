package tech.arqyon.hireflow.jobs;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {

    List<Job> findByPostedByOrderByCreatedAtDesc(UUID postedBy);

    /**
     * Public search: only open, unexpired jobs, newest published first.
     * Filters are optional; q matches title or description.
     */
    @Query("""
        select j from Job j
        where j.status = 'open'
          and (j.expiresAt is null or j.expiresAt > :now)
          and (:q is null
               or lower(j.title) like lower(concat('%', :q, '%'))
               or lower(j.description) like lower(concat('%', :q, '%')))
          and (:location is null
               or lower(j.location) like lower(concat('%', :location, '%')))
          and (:workplace is null or j.workplace = :workplace)
          and (:jobType is null or j.jobType = :jobType)
          and (:level is null or j.level = :level)
        order by j.publishedAt desc, j.id desc
        """)
    Page<Job> searchPublic(@Param("now") Instant now,
                           @Param("q") String q,
                           @Param("location") String location,
                           @Param("workplace") String workplace,
                           @Param("jobType") String jobType,
                           @Param("level") String level,
                           Pageable pageable);
}
