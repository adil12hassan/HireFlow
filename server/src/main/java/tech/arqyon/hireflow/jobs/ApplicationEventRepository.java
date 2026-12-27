package tech.arqyon.hireflow.jobs;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationEventRepository
        extends JpaRepository<ApplicationEvent, UUID> {

    List<ApplicationEvent> findByApplicationIdOrderByCreatedAtAsc(
        UUID applicationId);

    List<ApplicationEvent> findByApplicationIdInOrderByCreatedAtAsc(
        List<UUID> applicationIds);
}
