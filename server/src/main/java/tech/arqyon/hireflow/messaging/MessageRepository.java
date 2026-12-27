package tech.arqyon.hireflow.messaging;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    Optional<Message> findBySenderIdAndClientId(UUID senderId,
                                                UUID clientId);

    Page<Message> findByConversationIdOrderByCreatedAtDescIdDesc(
        UUID conversationId, Pageable pageable);

    Optional<Message> findFirstByConversationIdOrderByCreatedAtDescIdDesc(
        UUID conversationId);

    List<Message> findByConversationIdInOrderByCreatedAtDesc(
        List<UUID> conversationIds);

    @Query("""
        select count(msg) from Message msg
        where msg.conversationId = :conversationId
          and msg.senderId <> :me
          and msg.deletedAt is null
          and (:after is null or msg.createdAt > :after)
        """)
    long countUnread(@Param("conversationId") UUID conversationId,
                     @Param("me") UUID me,
                     @Param("after") Instant after);
}
