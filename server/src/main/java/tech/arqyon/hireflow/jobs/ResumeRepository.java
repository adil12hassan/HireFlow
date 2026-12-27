package tech.arqyon.hireflow.jobs;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    Optional<Resume> findByIdAndOwnerIdAndDeletedAtIsNull(
        UUID id, UUID ownerId);
}
