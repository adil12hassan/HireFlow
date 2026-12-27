package tech.arqyon.hireflow.notifications;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceTokenRepository
        extends JpaRepository<DeviceToken, UUID> {

    Optional<DeviceToken> findByToken(String token);
}
