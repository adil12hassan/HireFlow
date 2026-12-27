package tech.arqyon.hireflow.notifications;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    Optional<Notification> findFirstByRecipientIdAndGroupKeyAndReadAtIsNull(
        UUID recipientId, String groupKey);

    Page<Notification> findByRecipientIdOrderByUpdatedAtDesc(
        UUID recipientId, Pageable pageable);

    long countByRecipientIdAndReadAtIsNull(UUID recipientId);

    @Modifying
    @Query("""
        update Notification n set n.readAt = :now
        where n.recipientId = :recipientId and n.readAt is null
        """)
    int markAllRead(@Param("recipientId") UUID recipientId,
                    @Param("now") Instant now);
}
