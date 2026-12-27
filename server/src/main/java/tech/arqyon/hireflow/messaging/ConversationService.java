package tech.arqyon.hireflow.messaging;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.messaging.MessagingDtos.ConversationResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.DirectConversationRequest;
import tech.arqyon.hireflow.messaging.MessagingDtos.GroupConversationRequest;
import tech.arqyon.hireflow.messaging.MessagingDtos.MessageResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.PageResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.ProfileSummary;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

/**
 * Conversations. Connected members land active in the inbox;
 * everyone else waits in message requests until they accept or
 * reply. A declined recipient stays declined for that sender: a new
 * attempt answers 403 message_declined instead of reopening.
 * There is no starred flag in the schema, so none is invented here.
 */
@Service
public class ConversationService {

    private final ConversationRepository conversations;
    private final ConversationMemberRepository members;
    private final MessageRepository messages;
    private final ProfileRepository profiles;
    private final BlockRepository blocks;
    private final ConnectionRepository connections;
    private final MessageService messageService;

    public ConversationService(ConversationRepository conversations,
                               ConversationMemberRepository members,
                               MessageRepository messages,
                               ProfileRepository profiles,
                               BlockRepository blocks,
                               ConnectionRepository connections,
                               MessageService messageService) {
        this.conversations = conversations;
        this.members = members;
        this.messages = messages;
        this.profiles = profiles;
        this.blocks = blocks;
        this.connections = connections;
        this.messageService = messageService;
    }

    @Transactional
    public ConversationResponse direct(
            UUID userId, DirectConversationRequest request) {
        UUID targetId = request.profileId();
        if (userId.equals(targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "self_message", "You cannot message yourself.");
        }
        MessagingSupport.requireProfile(profiles, userId);
        MessagingSupport.requireTargetProfile(profiles, targetId);
        if (blocks.existsBetween(userId, targetId)) {
            throw ApiException.notFound("Profile");
        }
        boolean connected = MessagingSupport.isConnected(connections,
            userId, targetId);
        Conversation conversation = conversations
            .findByDirectKey(MessagingSupport.directKey(userId, targetId))
            .orElse(null);
        if (conversation == null) {
            conversation = conversations.save(new Conversation(false,
                MessagingSupport.directKey(userId, targetId)));
            members.save(new ConversationMember(conversation.getId(),
                userId, "active"));
            members.save(new ConversationMember(conversation.getId(),
                targetId, connected ? "active" : "request"));
        } else {
            ConversationMember mine = member(conversation.getId(),
                userId);
            ConversationMember theirs = member(conversation.getId(),
                targetId);
            if (theirs != null && "declined".equals(theirs.getState())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                    "message_declined",
                    "This person declined your message request.");
            }
            if (mine != null && "declined".equals(mine.getState())) {
                // I declined before and now I initiate: reactivate me,
                // and them as request unless we are connected (an
                // already-active other side stays active).
                mine.setState("active");
                members.save(mine);
                if (theirs != null
                        && !"active".equals(theirs.getState())) {
                    theirs.setState(connected ? "active" : "request");
                    members.save(theirs);
                }
            } else if (connected) {
                if (mine != null && "request".equals(mine.getState())) {
                    mine.setState("active");
                    members.save(mine);
                }
                if (theirs != null
                        && "request".equals(theirs.getState())) {
                    theirs.setState("active");
                    members.save(theirs);
                }
            }
        }
        sendFirstMessage(userId, conversation.getId(), request.body(),
            request.clientId());
        return response(userId, conversation);
    }

    @Transactional
    public ConversationResponse group(
            UUID userId, GroupConversationRequest request) {
        MessagingSupport.requireProfile(profiles, userId);
        // Duplicates and self are removed; 2..20 others must remain.
        LinkedHashSet<UUID> others = new LinkedHashSet<>(
            request.memberIds());
        others.remove(userId);
        if (others.size() < 2 || others.size() > 20) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_members",
                "A group needs 2 to 20 other members.");
        }
        for (UUID memberId : others) {
            MessagingSupport.requireTargetProfile(profiles, memberId);
            if (blocks.existsBetween(userId, memberId)) {
                throw ApiException.notFound("Profile");
            }
        }
        Conversation conversation =
            conversations.save(new Conversation(true, null));
        members.save(new ConversationMember(conversation.getId(),
            userId, "active"));
        for (UUID memberId : others) {
            boolean connected = MessagingSupport.isConnected(
                connections, userId, memberId);
            members.save(new ConversationMember(conversation.getId(),
                memberId, connected ? "active" : "request"));
        }
        sendFirstMessage(userId, conversation.getId(), request.body(),
            request.clientId());
        return response(userId, conversation);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> myConversations(
            UUID userId, String box, int page, int size) {
        MessagingSupport.requireProfile(profiles, userId);
        var pageable = MessagingSupport.page(page, size);
        Page<Object[]> result = switch (box) {
            case "inbox" -> members.findMineByState(userId, "active",
                pageable);
            case "requests" -> members.findMineByState(userId, "request",
                pageable);
            case "unread" -> members.findMineUnread(userId, pageable);
            default -> throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_box",
                "Box must be inbox, requests or unread.");
        };
        List<ConversationResponse> items = new ArrayList<>();
        for (Object[] row : result.getContent()) {
            items.add(response(userId, (Conversation) row[1]));
        }
        return new PageResponse<>(items, result.getNumber(),
            result.getSize(), result.getTotalElements());
    }

    @Transactional
    public ConversationResponse accept(UUID userId,
                                       UUID conversationId) {
        return changeState(userId, conversationId, "active");
    }

    @Transactional
    public ConversationResponse decline(UUID userId,
                                        UUID conversationId) {
        return changeState(userId, conversationId, "declined");
    }

    @Transactional
    public ConversationResponse markRead(UUID userId,
                                         UUID conversationId) {
        MessagingSupport.requireProfile(profiles, userId);
        ConversationMember me = MessagingSupport.requireMember(members,
            conversationId, userId);
        me.setLastReadAt(Instant.now());
        members.save(me);
        return response(userId, requireConversation(conversationId));
    }

    @Transactional
    public ConversationResponse mute(UUID userId, UUID conversationId,
                                     boolean muted) {
        MessagingSupport.requireProfile(profiles, userId);
        ConversationMember me = MessagingSupport.requireMember(members,
            conversationId, userId);
        me.setMuted(muted);
        members.save(me);
        return response(userId, requireConversation(conversationId));
    }

    private ConversationResponse changeState(UUID userId,
                                             UUID conversationId,
                                             String newState) {
        MessagingSupport.requireProfile(profiles, userId);
        ConversationMember me = MessagingSupport.requireMember(members,
            conversationId, userId);
        if (!"request".equals(me.getState())) {
            throw new ApiException(HttpStatus.CONFLICT,
                "invalid_transition",
                "Only a message request can be accepted or declined.");
        }
        me.setState(newState);
        members.save(me);
        return response(userId, requireConversation(conversationId));
    }

    private void sendFirstMessage(UUID userId, UUID conversationId,
                                  String body, UUID clientId) {
        if (body != null && !body.isBlank()) {
            messageService.send(userId, conversationId, body,
                clientId == null ? UUID.randomUUID() : clientId);
        }
    }

    private ConversationMember member(UUID conversationId,
                                      UUID profileId) {
        return members
            .findByIdConversationIdAndIdProfileId(conversationId,
                profileId)
            .orElse(null);
    }

    private Conversation requireConversation(UUID conversationId) {
        return conversations.findById(conversationId)
            .orElseThrow(() -> ApiException.notFound("Conversation"));
    }

    private ConversationResponse response(UUID userId,
                                          Conversation conversation) {
        List<ConversationMember> allMembers =
            members.findByIdConversationId(conversation.getId());
        ConversationMember me = allMembers.stream()
            .filter(m -> m.getId().getProfileId().equals(userId))
            .findFirst().orElse(null);
        Map<UUID, Profile> people = profiles.findAllById(
                allMembers.stream()
                    .map(m -> m.getId().getProfileId())
                    .collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(Profile::getId,
                Function.identity()));
        List<ProfileSummary> others = allMembers.stream()
            .filter(m -> !m.getId().getProfileId().equals(userId))
            .map(m -> ProfileSummary.from(
                people.get(m.getId().getProfileId())))
            .filter(summary -> summary != null)
            .toList();
        MessageResponse lastMessage = messages
            .findFirstByConversationIdOrderByCreatedAtDescIdDesc(
                conversation.getId())
            .map(m -> MessageResponse.from(m,
                people.get(m.getSenderId()) == null
                    ? profiles.findById(m.getSenderId()).orElse(null)
                    : people.get(m.getSenderId())))
            .orElse(null);
        long unread = me == null ? 0 : messages.countUnread(
            conversation.getId(), userId, me.getLastReadAt());
        return new ConversationResponse(conversation.getId(),
            conversation.isGroup(),
            me == null ? null : me.getState(),
            me != null && me.isMuted(),
            others, lastMessage, unread,
            conversation.getLastMessageAt(),
            conversation.getCreatedAt());
    }
}
