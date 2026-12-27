package tech.arqyon.hireflow.messaging;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationMemberRepository
        extends JpaRepository<ConversationMember, ConversationMember.Id> {

    Optional<ConversationMember> findByIdConversationIdAndIdProfileId(
        UUID conversationId, UUID profileId);

    List<ConversationMember> findByIdConversationId(UUID conversationId);

    List<ConversationMember> findByIdConversationIdIn(
        List<UUID> conversationIds);

    /** My conversations in one state, most recent activity first. */
    @Query(value = """
        select m, c from ConversationMember m
        join Conversation c on c.id = m.id.conversationId
        where m.id.profileId = :me and m.state = :state
        order by c.lastMessageAt desc nulls last, c.createdAt desc
        """, countQuery = """
        select count(m) from ConversationMember m
        where m.id.profileId = :me and m.state = :state
        """)
    Page<Object[]> findMineByState(@Param("me") UUID me,
                                   @Param("state") String state,
                                   Pageable pageable);

    /** Active conversations with messages after my last read. */
    @Query(value = """
        select m, c from ConversationMember m
        join Conversation c on c.id = m.id.conversationId
        where m.id.profileId = :me and m.state = 'active'
          and exists (
              select msg from Message msg
              where msg.conversationId = c.id
                and msg.senderId <> :me
                and msg.deletedAt is null
                and (m.lastReadAt is null
                     or msg.createdAt > m.lastReadAt))
        order by c.lastMessageAt desc nulls last, c.createdAt desc
        """, countQuery = """
        select count(m) from ConversationMember m
        join Conversation c on c.id = m.id.conversationId
        where m.id.profileId = :me and m.state = 'active'
          and exists (
              select msg from Message msg
              where msg.conversationId = c.id
                and msg.senderId <> :me
                and msg.deletedAt is null
                and (m.lastReadAt is null
                     or msg.createdAt > m.lastReadAt))
        """)
    Page<Object[]> findMineUnread(@Param("me") UUID me,
                                  Pageable pageable);
}
