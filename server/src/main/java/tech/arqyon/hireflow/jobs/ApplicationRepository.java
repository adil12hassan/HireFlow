package tech.arqyon.hireflow.jobs;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository
        extends JpaRepository<Application, UUID> {

    boolean existsByJobIdAndApplicantId(UUID jobId, UUID applicantId);

    List<Application> findByApplicantIdOrderByCreatedAtDesc(UUID applicantId);

    List<Application> findByJobIdOrderByCreatedAtAsc(UUID jobId);

    List<Application> findByJobIdAndStatusOrderByCreatedAtAsc(
        UUID jobId, String status);
}
