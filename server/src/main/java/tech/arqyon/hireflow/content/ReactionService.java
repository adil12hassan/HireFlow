package tech.arqyon.hireflow.content;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.ProfileSummary;
import tech.arqyon.hireflow.content.ContentDtos.ReactionRequest;
import tech.arqyon.hireflow.content.ContentDtos.ReactionResponse;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Reactions: one per person per post. First reaction increments the
 * counter atomically; changing kind keeps the count; removing
 * decrements. Removal is idempotent.
 */
@Service
public class ReactionService {

    private final PostRepository posts;
    private final ReactionRepository reactions;
    private final ProfileRepository profiles;
    private final BlockRepository blocks;
    private final ConnectionRepository connections;
    private final NotificationService notifications;

    public ReactionService(PostRepository posts,
                           ReactionRepository reactions,
                           ProfileRepository profiles,
                           BlockRepository blocks,
                           ConnectionRepository connections,
                           NotificationService notifications) {
        this.posts = posts;
        this.reactions = reactions;
        this.profiles = profiles;
        this.blocks = blocks;
        this.connections = connections;
        this.notifications = notifications;
    }

    @Transactional
    public ReactionResponse react(UUID userId, UUID postId,
                                  ReactionRequest request) {
        ContentSupport.requireProfile(profiles, userId);
        Post post = ContentSupport.requireVisible(userId, postId, posts,
            blocks, connections);
        Optional<Reaction> existing =
            reactions.findByIdPostIdAndIdProfileId(postId, userId);
        Reaction reaction;
        if (existing.isPresent()) {
            reaction = existing.get();
            reaction.setKind(request.kind());
            reactions.save(reaction);
        } else {
            reaction = reactions.save(
                new Reaction(postId, userId, request.kind()));
            posts.incrementReactionCount(postId);
            notifications.notify(post.getAuthorId(), "reaction",
                userId, "post", postId);
        }
        Profile me = profiles.findById(userId).orElse(null);
        return new ReactionResponse(ProfileSummary.from(me),
            reaction.getKind(), reaction.getCreatedAt());
    }

    @Transactional
    public void remove(UUID userId, UUID postId) {
        ContentSupport.requireProfile(profiles, userId);
        ContentSupport.requireVisible(userId, postId, posts, blocks,
            connections);
        Optional<Reaction> existing =
            reactions.findByIdPostIdAndIdProfileId(postId, userId);
        if (existing.isPresent()) {
            reactions.delete(existing.get());
            posts.decrementReactionCount(postId);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ReactionResponse> list(UUID userId, UUID postId,
                                               int page, int size) {
        ContentSupport.requireProfile(profiles, userId);
        ContentSupport.requireVisible(userId, postId, posts, blocks,
            connections);
        Page<Reaction> result = reactions
            .findByIdPostIdOrderByCreatedAtDesc(postId,
                ContentSupport.page(page, size));
        Map<UUID, Profile> people = new HashMap<>();
        profiles.findAllById(result.getContent().stream()
            .map(r -> r.getId().getProfileId())
            .collect(Collectors.toSet()))
            .forEach(p -> people.put(p.getId(), p));
        return new PageResponse<>(result.getContent().stream()
            .map(r -> new ReactionResponse(
                ProfileSummary.from(people.get(r.getId().getProfileId())),
                r.getKind(), r.getCreatedAt())).toList(),
            result.getNumber(), result.getSize(),
            result.getTotalElements());
    }
}
