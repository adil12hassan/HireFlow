package tech.arqyon.hireflow.profile;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileSkillRepository
        extends JpaRepository<ProfileSkill, ProfileSkill.Id> {
    List<ProfileSkill> findByIdProfileIdOrderByPositionAsc(UUID profileId);
    void deleteByIdProfileId(UUID profileId);
}
