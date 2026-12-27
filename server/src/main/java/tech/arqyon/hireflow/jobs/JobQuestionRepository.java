package tech.arqyon.hireflow.jobs;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobQuestionRepository
        extends JpaRepository<JobQuestion, UUID> {

    List<JobQuestion> findByJobIdOrderByPositionAsc(UUID jobId);

    void deleteByJobId(UUID jobId);
}
