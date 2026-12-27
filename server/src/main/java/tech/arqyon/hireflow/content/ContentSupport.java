package tech.arqyon.hireflow.content;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

/**
 * The single post visibility rule, used everywhere:
 * deleted post is hidden; a block in either direction between viewer
 * and author hides the post; audience public is visible; audience
 * connections is visible to the author and accepted connections only.
 * Hidden always answers 404 so existence does not leak.
 */
final class ContentSupport {

    private ContentSupport() {
    }

    static void requireProfile(ProfileRepository profiles, UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    static PageRequest page(int page, int size) {
        return PageRequest.of(Math.max(page, 0),
            Math.min(Math.max(size, 1), 50));
    }

    static boolean isVisible(UUID viewerId, Post post,
                             BlockRepository blocks,
                             ConnectionRepository connections) {
        if (post.getDeletedAt() != null) {
            return false;
        }
        if (viewerId.equals(post.getAuthorId())) {
            return true;
        }
        if (blocks.existsBetween(viewerId, post.getAuthorId())) {
            return false;
        }
        if ("public".equals(post.getAudience())) {
            return true;
        }
        return connections.findPair(viewerId, post.getAuthorId())
            .map(pair -> "accepted".equals(pair.getStatus()))
            .orElse(false);
    }

    static Post requireVisible(UUID viewerId, UUID postId,
                               PostRepository posts,
                               BlockRepository blocks,
                               ConnectionRepository connections) {
        Post post = posts.findById(postId)
            .orElseThrow(() -> ApiException.notFound("Post"));
        if (!isVisible(viewerId, post, blocks, connections)) {
            throw ApiException.notFound("Post");
        }
        return post;
    }

    /** Public view: public audience, not deleted, no viewer. */
    static Post requirePublic(UUID postId, PostRepository posts) {
        Post post = posts.findById(postId)
            .orElseThrow(() -> ApiException.notFound("Post"));
        if (post.getDeletedAt() != null
                || !"public".equals(post.getAudience())) {
            throw ApiException.notFound("Post");
        }
        return post;
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
