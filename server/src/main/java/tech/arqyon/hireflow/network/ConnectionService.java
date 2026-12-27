package tech.arqyon.hireflow.network;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.NetworkDtos.ConnectionResponse;
import tech.arqyon.hireflow.network.NetworkDtos.CreateConnectionRequest;
import tech.arqyon.hireflow.network.NetworkDtos.PageResponse;
import tech.arqyon.hireflow.network.NetworkDtos.RelationshipResponse;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Connections: one row per pair. A block in either direction hides the
 * other profile completely, and a declined pair waits out a 21 day
 * cooldown before a new invitation can reuse the row.
 */
@Service
public class ConnectionService {

    static final Duration REINVITE_COOLDOWN = Duration.ofDays(21);
    static final int WEEKLY_INVITATION_CAP = 100;

    private final ConnectionRepository connections;
    private final BlockRepository blocks;
    private final ProfileRepository profiles;
    private final NotificationService notifications;

    public ConnectionService(ConnectionRepository connections,
                             BlockRepository blocks,
                             ProfileRepository profiles,
                             NotificationService notifications) {
        this.connections = connections;
        this.blocks = blocks;
        this.profiles = profiles;
        this.notifications = notifications;
    }

    @Transactional
    public ConnectionResponse send(UUID userId,
                                   CreateConnectionRequest request) {
        UUID targetId = request.addresseeId();
        if (userId.equals(targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "self_connection",
                "You cannot connect with yourself.");
        }
        NetworkSupport.requireProfile(profiles, userId);
        Profile target = NetworkSupport.requireTargetProfile(profiles,
            targetId);
        if (blocks.existsBetween(userId, targetId)) {
            throw ApiException.notFound("Profile");
        }
        Instant now = Instant.now();
        Connection existing = connections.findPair(userId, targetId)
            .orElse(null);
        if (existing != null) {
            switch (existing.getStatus()) {
                case "accepted" -> throw conflict("already_connected",
                    "You are already connected.");
                case "pending" -> {
                    if (existing.getRequesterId().equals(userId)) {
                        throw conflict("request_pending",
                            "Your invitation is already pending.");
                    }
                    throw conflict("incoming_request_exists",
                        "This person already sent you an invitation.");
                }
                default -> {
                    Instant since = existing.getRespondedAt() != null
                        ? existing.getRespondedAt()
                        : existing.getUpdatedAt();
                    if (since != null
                            && since.isAfter(now.minus(REINVITE_COOLDOWN))) {
                        throw conflict("reinvite_cooldown",
                            "Wait before sending another invitation "
                                + "to this person.");
                    }
                }
            }
        }
        long sentThisWeek = connections
            .countByRequesterIdAndCreatedAtAfter(userId,
                now.minus(Duration.ofDays(7)));
        if (sentThisWeek >= WEEKLY_INVITATION_CAP) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "invitation_limit",
                "Weekly invitation limit reached. Try again later.");
        }
        String note = NetworkSupport.blankToNull(request.note());
        Connection saved;
        if (existing != null) {
            existing.setRequesterId(userId);
            existing.setAddresseeId(targetId);
            existing.setStatus("pending");
            existing.setNote(note);
            existing.setRespondedAt(null);
            existing.setCreatedAt(now);
            saved = connections.save(existing);
        } else {
            saved = connections.save(new Connection(userId, targetId, note));
        }
        notifications.notify(targetId, "connection_request", userId,
            "connection", saved.getId());
        return ConnectionResponse.from(saved, target);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConnectionResponse> myConnections(
            UUID userId, int page, int size) {
        NetworkSupport.requireProfile(profiles, userId);
        return toPage(connections.findAccepted(userId,
            NetworkSupport.page(page, size)), userId, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConnectionResponse> incomingRequests(
            UUID userId, int page, int size) {
        NetworkSupport.requireProfile(profiles, userId);
        return toPage(connections
            .findByAddresseeIdAndStatusOrderByCreatedAtDesc(userId,
                "pending", NetworkSupport.page(page, size)),
            userId, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConnectionResponse> sentRequests(
            UUID userId, int page, int size) {
        NetworkSupport.requireProfile(profiles, userId);
        return toPage(connections
            .findByRequesterIdAndStatusOrderByCreatedAtDesc(userId,
                "pending", NetworkSupport.page(page, size)),
            userId, page, size);
    }

    @Transactional
    public ConnectionResponse accept(UUID userId, UUID connectionId) {
        return respond(userId, connectionId, "accepted", true);
    }

    @Transactional
    public ConnectionResponse ignore(UUID userId, UUID connectionId) {
        return respond(userId, connectionId, "ignored", true);
    }

    @Transactional
    public ConnectionResponse withdraw(UUID userId, UUID connectionId) {
        return respond(userId, connectionId, "withdrawn", false);
    }

    @Transactional
    public void remove(UUID userId, UUID profileId) {
        NetworkSupport.requireProfile(profiles, userId);
        Connection connection = connections.findPair(userId, profileId)
            .filter(c -> "accepted".equals(c.getStatus()))
            .orElseThrow(() -> ApiException.notFound("Connection"));
        connection.setStatus("removed");
        connection.setRespondedAt(Instant.now());
        connections.save(connection);
    }

    @Transactional(readOnly = true)
    public RelationshipResponse relationship(UUID userId, UUID profileId) {
        NetworkSupport.requireProfile(profiles, userId);
        NetworkSupport.requireTargetProfile(profiles, profileId);
        if (userId.equals(profileId)) {
            return new RelationshipResponse("none");
        }
        if (blocks.existsByIdBlockerIdAndIdBlockedId(userId, profileId)) {
            return new RelationshipResponse("blocked_by_me");
        }
        if (blocks.existsByIdBlockerIdAndIdBlockedId(profileId, userId)) {
            // Never reveal that they blocked the caller.
            return new RelationshipResponse("none");
        }
        return connections.findPair(userId, profileId)
            .map(connection -> new RelationshipResponse(
                switch (connection.getStatus()) {
                    case "accepted" -> "accepted";
                    case "pending" -> connection.getRequesterId()
                        .equals(userId)
                        ? "pending_sent" : "pending_received";
                    default -> "none";
                }))
            .orElseGet(() -> new RelationshipResponse("none"));
    }

    private ConnectionResponse respond(UUID userId, UUID connectionId,
                                       String newStatus,
                                       boolean addresseeActs) {
        NetworkSupport.requireProfile(profiles, userId);
        Connection connection = connections.findById(connectionId)
            .orElseThrow(() -> ApiException.notFound("Connection"));
        boolean party = connection.getRequesterId().equals(userId)
            || connection.getAddresseeId().equals(userId);
        if (!party) {
            throw ApiException.notFound("Connection");
        }
        UUID actor = addresseeActs
            ? connection.getAddresseeId() : connection.getRequesterId();
        if (!actor.equals(userId)
                || !"pending".equals(connection.getStatus())) {
            throw conflict("invalid_transition",
                "This invitation cannot move to " + newStatus + ".");
        }
        connection.setStatus(newStatus);
        connection.setRespondedAt(Instant.now());
        Connection saved = connections.save(connection);
        if ("accepted".equals(newStatus)) {
            notifications.notify(saved.getRequesterId(),
                "connection_accepted", userId, "connection",
                saved.getId());
        }
        UUID otherId = saved.getRequesterId().equals(userId)
            ? saved.getAddresseeId() : saved.getRequesterId();
        Profile other = profiles.findById(otherId).orElse(null);
        return ConnectionResponse.from(saved, other);
    }

    private PageResponse<ConnectionResponse> toPage(
            Page<Connection> result, UUID userId, int page, int size) {
        var pageable = NetworkSupport.page(page, size);
        return new PageResponse<>(
            result.getContent().stream()
                .map(connection -> {
                    UUID otherId = connection.getRequesterId().equals(userId)
                        ? connection.getAddresseeId()
                        : connection.getRequesterId();
                    Profile other = profiles.findById(otherId)
                        .filter(p -> p.getDeletedAt() == null)
                        .orElse(null);
                    return ConnectionResponse.from(connection, other);
                })
                .toList(),
            pageable.getPageNumber(), pageable.getPageSize(),
            result.getTotalElements());
    }

    private ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
