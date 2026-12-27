package tech.arqyon.hireflow.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.NetworkDtos.ConnectionResponse;
import tech.arqyon.hireflow.network.NetworkDtos.CreateConnectionRequest;

class ConnectionServiceTest {

    private final ConnectionRepository connections =
        mock(ConnectionRepository.class);
    private final BlockRepository blocks = mock(BlockRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final ConnectionService service =
        new ConnectionService(connections, blocks, profiles,
            org.mockito.Mockito.mock(
                tech.arqyon.hireflow.notifications
                    .NotificationService.class));

    private final UUID me = UUID.randomUUID();
    private final UUID them = UUID.randomUUID();

    private Profile profile(UUID id) {
        return new Profile(id, "member-" + id.toString().substring(0, 8),
            "Test Member");
    }

    private Connection pair(String status, Instant respondedAt)
            throws Exception {
        Connection connection = new Connection(them, me, "old note");
        Field id = Connection.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(connection, UUID.randomUUID());
        connection.setStatus(status);
        connection.setRespondedAt(respondedAt);
        connection.setCreatedAt(Instant.now().minus(Duration.ofDays(40)));
        return connection;
    }

    private void stubProfilesAndNoBlock() {
        when(profiles.existsById(me)).thenReturn(true);
        when(profiles.findById(them)).thenReturn(Optional.of(profile(them)));
        when(blocks.existsBetween(me, them)).thenReturn(false);
    }

    @Test
    void reinviteWithinCooldownIsBlocked() throws Exception {
        stubProfilesAndNoBlock();
        when(connections.findPair(me, them)).thenReturn(Optional.of(
            pair("ignored", Instant.now().minus(Duration.ofDays(5)))));

        assertThatThrownBy(() -> service.send(me,
                new CreateConnectionRequest(them, "hello again")))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("reinvite_cooldown");
            });
    }

    @Test
    void reinviteAfterCooldownReusesRow() throws Exception {
        stubProfilesAndNoBlock();
        Connection existing = pair("ignored",
            Instant.now().minus(Duration.ofDays(30)));
        when(connections.findPair(me, them))
            .thenReturn(Optional.of(existing));
        when(connections.countByRequesterIdAndCreatedAtAfter(eq(me),
            any(Instant.class))).thenReturn(3L);
        when(connections.save(any(Connection.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        Instant before = Instant.now();
        ConnectionResponse response = service.send(me,
            new CreateConnectionRequest(them, "new note"));

        assertThat(response.status()).isEqualTo("pending");
        assertThat(response.requesterId()).isEqualTo(me);
        assertThat(response.addresseeId()).isEqualTo(them);
        assertThat(response.note()).isEqualTo("new note");
        assertThat(response.respondedAt()).isNull();
        assertThat(response.createdAt()).isAfterOrEqualTo(before);
        assertThat(response.id()).isEqualTo(existing.getId());
    }

    @Test
    void weeklyInvitationCapIsEnforced() {
        stubProfilesAndNoBlock();
        when(connections.findPair(me, them)).thenReturn(Optional.empty());
        when(connections.countByRequesterIdAndCreatedAtAfter(eq(me),
            any(Instant.class))).thenReturn(100L);

        assertThatThrownBy(() -> service.send(me,
                new CreateConnectionRequest(them, null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                assertThat(api.code()).isEqualTo("invitation_limit");
            });
    }

    @Test
    void acceptByWrongActorIsRejected() throws Exception {
        Connection pending = pair("pending", null);
        // pair() has them as requester and me as addressee; flip so the
        // caller is the requester trying to accept their own request.
        pending.setRequesterId(me);
        pending.setAddresseeId(them);
        when(profiles.existsById(me)).thenReturn(true);
        when(connections.findById(pending.getId()))
            .thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.accept(me, pending.getId()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("invalid_transition");
            });

        UUID stranger = UUID.randomUUID();
        when(profiles.existsById(stranger)).thenReturn(true);
        assertThatThrownBy(() -> service.accept(stranger, pending.getId()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void relationshipHidesBlockedByThem() {
        when(profiles.existsById(me)).thenReturn(true);
        when(profiles.findById(them)).thenReturn(Optional.of(profile(them)));
        when(blocks.existsByIdBlockerIdAndIdBlockedId(me, them))
            .thenReturn(false);
        when(blocks.existsByIdBlockerIdAndIdBlockedId(them, me))
            .thenReturn(true);

        assertThat(service.relationship(me, them).status())
            .isEqualTo("none");
    }

    @Test
    void relationshipShowsBlockedByMe() {
        when(profiles.existsById(me)).thenReturn(true);
        when(profiles.findById(them)).thenReturn(Optional.of(profile(them)));
        when(blocks.existsByIdBlockerIdAndIdBlockedId(me, them))
            .thenReturn(true);

        assertThat(service.relationship(me, them).status())
            .isEqualTo("blocked_by_me");
    }
}
