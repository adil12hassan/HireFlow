package tech.arqyon.hireflow.jobs;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationAnswerRepository
        extends JpaRepository<ApplicationAnswer, ApplicationAnswer.Id> {

    List<ApplicationAnswer> findByIdApplicationId(UUID applicationId);

    List<ApplicationAnswer> findByIdApplicationIdIn(
        List<UUID> applicationIds);
}
