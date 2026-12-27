package tech.arqyon.hireflow.network;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.network.NetworkDtos.ConnectionResponse;
import tech.arqyon.hireflow.network.NetworkDtos.CreateConnectionRequest;
import tech.arqyon.hireflow.network.NetworkDtos.PageResponse;
import tech.arqyon.hireflow.network.NetworkDtos.RelationshipResponse;

/** Connections. Ownership comes from the JWT subject. */
@RestController
public class ConnectionController {

    private final ConnectionService service;

    public ConnectionController(ConnectionService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/connections")
    @ResponseStatus(HttpStatus.CREATED)
    ConnectionResponse send(@AuthenticationPrincipal Jwt jwt,
                            @Valid @RequestBody
                            CreateConnectionRequest request) {
        return service.send(userId(jwt), request);
    }

    @GetMapping("/api/v1/me/connections")
    PageResponse<ConnectionResponse> myConnections(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.myConnections(userId(jwt), page, size);
    }

    @GetMapping("/api/v1/me/connections/requests")
    PageResponse<ConnectionResponse> incomingRequests(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.incomingRequests(userId(jwt), page, size);
    }

    @GetMapping("/api/v1/me/connections/sent")
    PageResponse<ConnectionResponse> sentRequests(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.sentRequests(userId(jwt), page, size);
    }

    @PostMapping("/api/v1/connections/{id}/accept")
    ConnectionResponse accept(@AuthenticationPrincipal Jwt jwt,
                              @PathVariable UUID id) {
        return service.accept(userId(jwt), id);
    }

    @PostMapping("/api/v1/connections/{id}/ignore")
    ConnectionResponse ignore(@AuthenticationPrincipal Jwt jwt,
                              @PathVariable UUID id) {
        return service.ignore(userId(jwt), id);
    }

    @PostMapping("/api/v1/connections/{id}/withdraw")
    ConnectionResponse withdraw(@AuthenticationPrincipal Jwt jwt,
                                @PathVariable UUID id) {
        return service.withdraw(userId(jwt), id);
    }

    @DeleteMapping("/api/v1/connections/{profileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID profileId) {
        service.remove(userId(jwt), profileId);
    }

    @GetMapping("/api/v1/connections/relationship/{profileId}")
    RelationshipResponse relationship(@AuthenticationPrincipal Jwt jwt,
                                      @PathVariable UUID profileId) {
        return service.relationship(userId(jwt), profileId);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
