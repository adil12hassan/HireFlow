package tech.arqyon.hireflow.profile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperienceRepository extends JpaRepository<Experience, UUID> {
    List<Experience> findByProfileIdOrderByPositionAscStartDateDesc(UUID profileId);
    Optional<Experience> findByIdAndProfileId(UUID id, UUID profileId);
}
