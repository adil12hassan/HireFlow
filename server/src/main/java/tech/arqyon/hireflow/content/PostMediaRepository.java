package tech.arqyon.hireflow.content;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostMediaRepository extends JpaRepository<PostMedia, UUID> {

    List<PostMedia> findByPostIdOrderByPositionAsc(UUID postId);

    List<PostMedia> findByPostIdInOrderByPositionAsc(
        Collection<UUID> postIds);
}
