package tech.arqyon.hireflow.messaging;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.messaging.MessagingDtos.MessageResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.PageResponse;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Messages with client-id idempotency: a retry with the same
 * clientId returns the existing message, with no duplicate row and
 * no second notification or push. Replying while in request state
 * accepts the conversation. Muted members get no message
 * notification. Presence and typing indicators are later work.
 */
@Service
public class MessageService {

    private final ConversationRepository conversations;
    private final ConversationMemberRepository members;
    private final MessageRepository messages;
    private final ProfileRepository profiles;
    private final BlockRepository blocks;
    private final NotificationService notifications;
    private final SimpMessagingTemplate websocket;

    public MessageService(ConversationRepository conversations,
                          ConversationMemberRepository members,
                          MessageRepository messages,
                          ProfileRepository profiles,
                          BlockRepository blocks,
                          NotificationService notifications,
                          SimpMessagingTemplate websocket) {
        this.conversations = conversations;
        this.members = members;
        this.messages = messages;
        this.profiles = profiles;
        this.blocks = blocks;
        this.notifications = notifications;
        this.websocket = websocket;
    }

    @Transactional
    public MessageResponse send(UUID userId, UUID conversationId,
                                String body, UUID clientId) {
        MessagingSupport.requireProfile(profiles, userId);
        var existing = messages.findBySenderIdAndClientId(userId,
            clientId);
        if (existing.isPresent()) {
            return response(existing.get());
        }
        ConversationMember me = MessagingSupport.requireMember(members,
            conversationId, userId);
        if ("declined".equals(me.getState())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                "message_declined",
                "This conversation was declined.");
        }
        Conversation conversation = conversations.findById(conversationId)
            .orElseThrow(() -> ApiException.notFound("Conversation"));
        List<ConversationMember> allMembers =
            members.findByIdConversationId(conversationId);
        if (!conversation.isGroup()) {
            for (ConversationMember other : allMembers) {
                UUID otherId = other.getId().getProfileId();
                if (!otherId.equals(userId)
                        && blocks.existsBetween(userId, otherId)) {
                    // Same hiding rule as the network module.
                    throw ApiException.notFound("Profile");
                }
            }
        }
        if ("request".equals(me.getState())) {
            // Replying accepts the message request.
            me.setState("active");
        }
        Instant now = Instant.now();
        Message saved = messages.save(new Message(conversationId, userId,
            body.trim(), clientId));
        conversation.setLastMessageAt(now);
        conversations.save(conversation);
        me.setLastReadAt(now);
        members.save(me);

        MessageResponse response = response(saved);
        for (ConversationMember other : allMembers) {
            UUID otherId = other.getId().getProfileId();
            if (otherId.equals(userId)
                    || "declined".equals(other.getState())) {
                continue;
            }
            if (!other.isMuted()) {
                notifications.notify(otherId,
                    "request".equals(other.getState())
                        ? "message_request" : "message",
                    userId, "conversation", conversationId);
            }
            push(otherId, response);
        }
        return response;
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> list(UUID userId,
                                              UUID conversationId,
                                              int page, int size) {
        MessagingSupport.requireProfile(profiles, userId);
        MessagingSupport.requireMember(members, conversationId, userId);
        Page<Message> result = messages
            .findByConversationIdOrderByCreatedAtDescIdDesc(
                conversationId, MessagingSupport.page(page, size));
        Map<UUID, Profile> senders = new HashMap<>();
        profiles.findAllById(result.getContent().stream()
                .map(Message::getSenderId).collect(Collectors.toSet()))
            .forEach(p -> senders.put(p.getId(), p));
        return new PageResponse<>(result.getContent().stream()
            .map(m -> MessageResponse.from(m,
                senders.get(m.getSenderId()))).toList(),
            result.getNumber(), result.getSize(),
            result.getTotalElements());
    }

    @Transactional
    public void delete(UUID userId, UUID messageId) {
        MessagingSupport.requireProfile(profiles, userId);
        Message message = messages.findById(messageId)
            .filter(m -> m.getSenderId().equals(userId)
                && m.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Message"));
        message.setDeletedAt(Instant.now());
        messages.save(message);
    }

    private void push(UUID recipientId, MessageResponse message) {
        try {
            websocket.convertAndSendToUser(recipientId.toString(),
                "/queue/messages", message);
        } catch (RuntimeException ignored) {
            // The message is saved; a failed live push must not fail
            // the send. The client catches up on next fetch.
        }
    }

    private MessageResponse response(Message message) {
        Profile sender = profiles.findById(message.getSenderId())
            .orElse(null);
        return MessageResponse.from(message, sender);
    }
}
