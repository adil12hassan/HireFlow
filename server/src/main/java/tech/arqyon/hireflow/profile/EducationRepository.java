package tech.arqyon.hireflow.profile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EducationRepository extends JpaRepository<Education, UUID> {
    List<Education> findByProfileIdOrderByPositionAsc(UUID profileId);
    Optional<Education> findByIdAndProfileId(UUID id, UUID profileId);
}
