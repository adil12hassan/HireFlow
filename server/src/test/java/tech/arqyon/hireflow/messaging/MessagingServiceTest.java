package tech.arqyon.hireflow.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.messaging.MessagingDtos.DirectConversationRequest;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.Connection;
import tech.arqyon.hireflow.network.ConnectionRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

class MessagingServiceTest {

    private final ConversationRepository conversations =
        mock(ConversationRepository.class);
    private final ConversationMemberRepository members =
        mock(ConversationMemberRepository.class);
    private final MessageRepository messages =
        mock(MessageRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final BlockRepository blocks = mock(BlockRepository.class);
    private final ConnectionRepository connections =
        mock(ConnectionRepository.class);
    private final NotificationService notifications =
        mock(NotificationService.class);
    private final SimpMessagingTemplate websocket =
        mock(SimpMessagingTemplate.class);

    private final MessageService messageService = new MessageService(
        conversations, members, messages, profiles, blocks,
        notifications, websocket);
    private final ConversationService conversationService =
        new ConversationService(conversations, members, messages,
            profiles, blocks, connections, messageService);

    private final UUID me = UUID.randomUUID();
    private final UUID them = UUID.randomUUID();
    private final List<ConversationMember> savedMembers =
        new ArrayList<>();

    private void stubProfiles() {
        when(profiles.existsById(any())).thenReturn(true);
        when(profiles.findById(any())).thenAnswer(invocation -> {
            UUID id = invocation.getArgument(0);
            return Optional.of(new Profile(id, "user-" + id, "User"));
        });
        when(profiles.findAllById(any())).thenAnswer(invocation -> {
            Iterable<UUID> ids = invocation.getArgument(0);
            List<Profile> result = new ArrayList<>();
            ids.forEach(id -> result.add(
                new Profile(id, "user-" + id, "User")));
            return result;
        });
        when(blocks.existsBetween(any(), any())).thenReturn(false);
        when(messages.findFirstByConversationIdOrderByCreatedAtDescIdDesc(
            any())).thenReturn(Optional.empty());
        when(messages.countUnread(any(), any(), any())).thenReturn(0L);
    }

    private void stubNewConversation() {
        when(conversations.findByDirectKey(any()))
            .thenReturn(Optional.empty());
        when(conversations.save(any())).thenAnswer(invocation -> {
            Conversation conversation = invocation.getArgument(0);
            setId(conversation, UUID.randomUUID());
            return conversation;
        });
        when(members.save(any())).thenAnswer(invocation -> {
            ConversationMember member = invocation.getArgument(0);
            savedMembers.removeIf(existing -> existing.getId()
                .equals(member.getId()));
            savedMembers.add(member);
            return member;
        });
        when(members.findByIdConversationId(any()))
            .thenAnswer(invocation -> new ArrayList<>(savedMembers));
    }

    private String stateOf(UUID profileId) {
        return savedMembers.stream()
            .filter(m -> m.getId().getProfileId().equals(profileId))
            .map(ConversationMember::getState)
            .findFirst().orElse(null);
    }

    @Test
    void directWithNonConnectionPutsRecipientInRequests() {
        stubProfiles();
        stubNewConversation();
        when(connections.findPair(me, them)).thenReturn(Optional.empty());

        conversationService.direct(me,
            new DirectConversationRequest(them, null, null));

        assertThat(stateOf(me)).isEqualTo("active");
        assertThat(stateOf(them)).isEqualTo("request");
    }

    @Test
    void directWithConnectionActivatesBoth() {
        stubProfiles();
        stubNewConversation();
        Connection pair = new Connection(me, them, null);
        pair.setStatus("accepted");
        when(connections.findPair(me, them))
            .thenReturn(Optional.of(pair));

        conversationService.direct(me,
            new DirectConversationRequest(them, null, null));

        assertThat(stateOf(me)).isEqualTo("active");
        assertThat(stateOf(them)).isEqualTo("active");
    }

    @Test
    void declinedRecipientBlocksNewAttempt() {
        stubProfiles();
        UUID conversationId = UUID.randomUUID();
        Conversation conversation = new Conversation(false, "key");
        setId(conversation, conversationId);
        when(conversations.findByDirectKey(any()))
            .thenReturn(Optional.of(conversation));
        when(members.findByIdConversationIdAndIdProfileId(
            conversationId, me)).thenReturn(Optional.of(
                new ConversationMember(conversationId, me, "active")));
        when(members.findByIdConversationIdAndIdProfileId(
            conversationId, them)).thenReturn(Optional.of(
                new ConversationMember(conversationId, them,
                    "declined")));

        assertThatThrownBy(() -> conversationService.direct(me,
                new DirectConversationRequest(them, "hello",
                    UUID.randomUUID())))
            .isInstanceOf(ApiException.class)
            .satisfies(ex -> {
                ApiException api = (ApiException) ex;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(api.code()).isEqualTo("message_declined");
            });
    }

    @Test
    void idempotentRetryReturnsExistingWithoutNotifying() {
        stubProfiles();
        UUID conversationId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        Message existing = new Message(conversationId, me, "hello",
            clientId);
        setId(existing, UUID.randomUUID());
        when(messages.findBySenderIdAndClientId(me, clientId))
            .thenReturn(Optional.of(existing));

        var response = messageService.send(me, conversationId, "hello",
            clientId);

        assertThat(response.id()).isEqualTo(existing.getId());
        verify(messages, never()).save(any());
        verify(notifications, never()).notify(any(), any(), any(),
            any(), any());
    }

    @Test
    void replyingAcceptsMessageRequest() {
        stubProfiles();
        UUID conversationId = UUID.randomUUID();
        ConversationMember mine = new ConversationMember(
            conversationId, me, "request");
        ConversationMember theirs = new ConversationMember(
            conversationId, them, "active");
        stubSend(conversationId, mine, theirs);

        messageService.send(me, conversationId, "thanks",
            UUID.randomUUID());

        assertThat(mine.getState()).isEqualTo("active");
        verify(notifications).notify(eq(them), eq("message"), eq(me),
            eq("conversation"), eq(conversationId));
    }

    @Test
    void mutedMemberGetsNoMessageNotification() {
        stubProfiles();
        UUID conversationId = UUID.randomUUID();
        ConversationMember mine = new ConversationMember(
            conversationId, me, "active");
        ConversationMember theirs = new ConversationMember(
            conversationId, them, "active");
        theirs.setMuted(true);
        stubSend(conversationId, mine, theirs);

        messageService.send(me, conversationId, "hello",
            UUID.randomUUID());

        verify(notifications, never()).notify(any(), any(), any(),
            any(), any());
        verify(websocket).convertAndSendToUser(eq(them.toString()),
            eq("/queue/messages"), any());
    }

    private void stubSend(UUID conversationId,
                          ConversationMember mine,
                          ConversationMember theirs) {
        when(messages.findBySenderIdAndClientId(any(), any()))
            .thenReturn(Optional.empty());
        when(members.findByIdConversationIdAndIdProfileId(
            conversationId, me)).thenReturn(Optional.of(mine));
        when(members.findByIdConversationId(conversationId))
            .thenReturn(List.of(mine, theirs));
        Conversation conversation = new Conversation(false, "key");
        setId(conversation, conversationId);
        when(conversations.findById(conversationId))
            .thenReturn(Optional.of(conversation));
        when(messages.save(any())).thenAnswer(invocation -> {
            Message message = invocation.getArgument(0);
            setId(message, UUID.randomUUID());
            return message;
        });
    }

    private void setId(Object entity, UUID id) {
        try {
            Field field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
