package tech.arqyon.hireflow.content;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.content.ContentDtos.CommentResponse;
import tech.arqyon.hireflow.content.ContentDtos.CreateCommentRequest;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.UpdateCommentRequest;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Comments with one reply level. When comments are disabled the post
 * author can still comment; everyone else gets 403 comments_disabled.
 * Counters move atomically with create/delete.
 */
@Service
public class CommentService {

    private final CommentRepository comments;
    private final PostRepository posts;
    private final ProfileRepository profiles;
    private final BlockRepository blocks;
    private final ConnectionRepository connections;
    private final NotificationService notifications;

    public CommentService(CommentRepository comments, PostRepository posts,
                          ProfileRepository profiles,
                          BlockRepository blocks,
                          ConnectionRepository connections,
                          NotificationService notifications) {
        this.comments = comments;
        this.posts = posts;
        this.profiles = profiles;
        this.blocks = blocks;
        this.connections = connections;
        this.notifications = notifications;
    }

    @Transactional
    public CommentResponse create(UUID userId, UUID postId,
                                  CreateCommentRequest request) {
        ContentSupport.requireProfile(profiles, userId);
        Post post = ContentSupport.requireVisible(userId, postId, posts,
            blocks, connections);
        if (!post.isCommentsEnabled()
                && !userId.equals(post.getAuthorId())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                "comments_disabled",
                "Comments are turned off for this post.");
        }
        Comment parent = null;
        if (request.parentId() != null) {
            parent = comments.findById(request.parentId())
                .filter(c -> c.getDeletedAt() == null)
                .orElseThrow(() -> invalidParent());
            if (!parent.getPostId().equals(postId)
                    || parent.getParentId() != null) {
                throw invalidParent();
            }
        }
        Comment comment = comments.save(new Comment(postId, userId,
            request.parentId(), request.body().trim()));
        posts.incrementCommentCount(postId);
        notifications.notify(post.getAuthorId(), "comment", userId,
            "post", postId);
        if (parent != null) {
            notifications.notify(parent.getAuthorId(), "comment",
                userId, "comment", parent.getId());
        }
        Profile me = profiles.findById(userId).orElse(null);
        return CommentResponse.from(comment, me);
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(UUID userId, UUID postId,
                                              int page, int size) {
        ContentSupport.requireProfile(profiles, userId);
        ContentSupport.requireVisible(userId, postId, posts, blocks,
            connections);
        return pageOf(postId, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> listPublic(UUID postId, int page,
                                                    int size) {
        ContentSupport.requirePublic(postId, posts);
        return pageOf(postId, page, size);
    }

    @Transactional
    public CommentResponse update(UUID userId, UUID commentId,
                                  UpdateCommentRequest request) {
        ContentSupport.requireProfile(profiles, userId);
        Comment comment = requireOwn(userId, commentId);
        comment.setBody(request.body().trim());
        comment.setEditedAt(Instant.now());
        comments.save(comment);
        Profile me = profiles.findById(userId).orElse(null);
        return CommentResponse.from(comment, me);
    }

    @Transactional
    public void delete(UUID userId, UUID commentId) {
        ContentSupport.requireProfile(profiles, userId);
        Comment comment = requireOwn(userId, commentId);
        comment.setDeletedAt(Instant.now());
        comments.save(comment);
        posts.decrementCommentCount(comment.getPostId());
    }

    private Comment requireOwn(UUID userId, UUID commentId) {
        return comments.findById(commentId)
            .filter(c -> c.getDeletedAt() == null
                && userId.equals(c.getAuthorId()))
            .orElseThrow(() -> ApiException.notFound("Comment"));
    }

    private ApiException invalidParent() {
        return new ApiException(HttpStatus.BAD_REQUEST, "invalid_parent",
            "Replies must belong to a top-level comment on this post.");
    }

    private PageResponse<CommentResponse> pageOf(UUID postId, int page,
                                                 int size) {
        Page<Comment> result = comments
            .findByPostIdAndDeletedAtIsNullOrderByCreatedAtAsc(postId,
                ContentSupport.page(page, size));
        Map<UUID, Profile> people = new HashMap<>();
        profiles.findAllById(result.getContent().stream()
            .map(Comment::getAuthorId).collect(Collectors.toSet()))
            .forEach(p -> people.put(p.getId(), p));
        return new PageResponse<>(result.getContent().stream()
            .map(c -> CommentResponse.from(c, people.get(c.getAuthorId())))
            .toList(),
            result.getNumber(), result.getSize(),
            result.getTotalElements());
    }
}
