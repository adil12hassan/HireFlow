package tech.arqyon.hireflow.notifications;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPrefRepository
        extends JpaRepository<NotificationPref, NotificationPref.Id> {

    List<NotificationPref> findByIdProfileId(UUID profileId);

    List<NotificationPref> findByIdProfileIdAndIdType(UUID profileId,
                                                      String type);
}
