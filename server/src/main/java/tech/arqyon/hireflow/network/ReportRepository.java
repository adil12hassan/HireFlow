package tech.arqyon.hireflow.network;

import java.util.Collection;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatusIn(
        UUID reporterId, String targetType, UUID targetId,
        Collection<String> statuses);

    Page<Report> findByStatusOrderByCreatedAtDesc(
        String status, Pageable pageable);

    Page<Report> findByReporterIdOrderByCreatedAtDesc(
        UUID reporterId, Pageable pageable);
}
