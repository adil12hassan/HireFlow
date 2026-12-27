package tech.arqyon.hireflow.content;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReactionRepository
        extends JpaRepository<Reaction, Reaction.Id> {

    Optional<Reaction> findByIdPostIdAndIdProfileId(
        UUID postId, UUID profileId);

    Page<Reaction> findByIdPostIdOrderByCreatedAtDesc(
        UUID postId, Pageable pageable);

    List<Reaction> findByIdProfileIdAndIdPostIdIn(
        UUID profileId, Collection<UUID> postIds);
}
