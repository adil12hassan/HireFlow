package tech.arqyon.hireflow.content;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.Company;
import tech.arqyon.hireflow.company.CompanyMemberRepository;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.content.ContentDtos.CompanySummary;
import tech.arqyon.hireflow.content.ContentDtos.CreatePostRequest;
import tech.arqyon.hireflow.content.ContentDtos.MediaRequest;
import tech.arqyon.hireflow.content.ContentDtos.MediaResponse;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.PostResponse;
import tech.arqyon.hireflow.content.ContentDtos.ProfileSummary;
import tech.arqyon.hireflow.content.ContentDtos.UpdatePostRequest;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

/**
 * Posts and the chronological feed. Media rows reference
 * already-uploaded storage paths; upload is a later section.
 * Note: the V4 check requires body or company, so a media-only
 * personal post stores an empty body and answers null.
 */
@Service
public class PostService {

    private final PostRepository posts;
    private final PostMediaRepository media;
    private final ReactionRepository reactions;
    private final ProfileRepository profiles;
    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final BlockRepository blocks;
    private final ConnectionRepository connections;
    private final JdbcTemplate jdbc;

    public PostService(PostRepository posts, PostMediaRepository media,
                       ReactionRepository reactions,
                       ProfileRepository profiles,
                       CompanyRepository companies,
                       CompanyMemberRepository members,
                       BlockRepository blocks,
                       ConnectionRepository connections,
                       JdbcTemplate jdbc) {
        this.posts = posts;
        this.media = media;
        this.reactions = reactions;
        this.profiles = profiles;
        this.companies = companies;
        this.members = members;
        this.blocks = blocks;
        this.connections = connections;
        this.jdbc = jdbc;
    }

    @Transactional
    public PostResponse create(UUID userId, CreatePostRequest request) {
        ContentSupport.requireProfile(profiles, userId);
        String body = ContentSupport.blankToNull(request.body());
        List<MediaRequest> mediaRequests =
            request.media() == null ? List.of() : request.media();
        if (body == null && mediaRequests.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "empty_post",
                "A post needs text or media.");
        }
        if (request.companyId() != null) {
            requireCompanyEditor(userId, request.companyId());
        }
        Post post = posts.save(new Post(userId, request.companyId(),
            body == null ? "" : body,
            request.audience() == null ? "public" : request.audience(),
            request.commentsEnabled() == null
                || request.commentsEnabled()));
        short position = 0;
        for (MediaRequest item : mediaRequests) {
            media.save(new PostMedia(post.getId(), item.storagePath(),
                item.mime(), item.width(), item.height(),
                ContentSupport.blankToNull(item.altText()), position++));
        }
        return assemble(userId, List.of(post)).get(0);
    }

    @Transactional(readOnly = true)
    public PageResponse<PostResponse> feed(UUID userId, int page, int size) {
        ContentSupport.requireProfile(profiles, userId);
        Page<Post> result = posts.feed(userId,
            ContentSupport.page(page, size));
        return pageOf(result, assemble(userId, result.getContent()));
    }

    @Transactional(readOnly = true)
    public PostResponse get(UUID userId, UUID postId) {
        ContentSupport.requireProfile(profiles, userId);
        Post post = ContentSupport.requireVisible(userId, postId, posts,
            blocks, connections);
        return assemble(userId, List.of(post)).get(0);
    }

    @Transactional(readOnly = true)
    public PostResponse getPublic(UUID postId) {
        Post post = ContentSupport.requirePublic(postId, posts);
        return assemble(null, List.of(post)).get(0);
    }

    @Transactional(readOnly = true)
    public PageResponse<PostResponse> myPosts(UUID userId, int page,
                                              int size) {
        ContentSupport.requireProfile(profiles, userId);
        Page<Post> result = posts
            .findByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId,
                ContentSupport.page(page, size));
        return pageOf(result, assemble(userId, result.getContent()));
    }

    @Transactional(readOnly = true)
    public PageResponse<PostResponse> publicProfilePosts(String slug,
                                                         int page,
                                                         int size) {
        Profile profile = profiles
            .findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .filter(Profile::isPublicProfile)
            .orElseThrow(() -> ApiException.notFound("Profile"));
        Page<Post> result = posts
            .findByAuthorIdAndAudienceAndDeletedAtIsNullOrderByCreatedAtDesc(
                profile.getId(), "public",
                ContentSupport.page(page, size));
        return pageOf(result, assemble(null, result.getContent()));
    }

    @Transactional(readOnly = true)
    public PageResponse<PostResponse> publicCompanyPosts(String slug,
                                                         int page,
                                                         int size) {
        Company company = companies
            .findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .orElseThrow(() -> ApiException.notFound("Company"));
        Page<Post> result = posts
            .findByCompanyIdAndAudienceAndDeletedAtIsNullOrderByCreatedAtDesc(
                company.getId(), "public",
                ContentSupport.page(page, size));
        return pageOf(result, assemble(null, result.getContent()));
    }

    @Transactional
    public PostResponse update(UUID userId, UUID postId,
                               UpdatePostRequest request) {
        ContentSupport.requireProfile(profiles, userId);
        Post post = requireEditable(userId, postId);
        if (request.body() != null) {
            String body = ContentSupport.blankToNull(request.body());
            if (body == null
                    && media.findByPostIdOrderByPositionAsc(postId)
                        .isEmpty()
                    && post.getCompanyId() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "empty_post", "A post needs text or media.");
            }
            post.setBody(body == null ? "" : body);
        }
        if (request.audience() != null) {
            post.setAudience(request.audience());
        }
        if (request.commentsEnabled() != null) {
            post.setCommentsEnabled(request.commentsEnabled());
        }
        post.setEditedAt(Instant.now());
        posts.save(post);
        return assemble(userId, List.of(post)).get(0);
    }

    @Transactional
    public void delete(UUID userId, UUID postId) {
        ContentSupport.requireProfile(profiles, userId);
        Post post = requireEditable(userId, postId);
        post.setDeletedAt(Instant.now());
        posts.save(post);
    }

    /** Author, or company owner/editor for company posts. */
    private Post requireEditable(UUID userId, UUID postId) {
        Post post = posts.findById(postId)
            .filter(p -> p.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Post"));
        if (userId.equals(post.getAuthorId())) {
            return post;
        }
        if (post.getCompanyId() != null && isCompanyEditor(userId,
                post.getCompanyId())) {
            return post;
        }
        throw ApiException.notFound("Post");
    }

    private boolean isCompanyEditor(UUID userId, UUID companyId) {
        return members.findByIdCompanyIdAndIdProfileId(companyId, userId)
            .map(member -> "owner".equals(member.getRole())
                || "editor".equals(member.getRole()))
            .orElse(false);
    }

    private void requireCompanyEditor(UUID userId, UUID companyId) {
        companies.findById(companyId)
            .filter(company -> company.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Company"));
        if (!isCompanyEditor(userId, companyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden",
                "Only a company owner or editor can post for it.");
        }
    }

    private PageResponse<PostResponse> pageOf(Page<Post> page,
                                              List<PostResponse> items) {
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
            page.getTotalElements());
    }

    /** Batch-assemble responses: author, company, media, my state. */
    List<PostResponse> assemble(UUID viewerId, List<Post> batch) {
        if (batch.isEmpty()) {
            return List.of();
        }
        List<UUID> postIds = batch.stream().map(Post::getId).toList();
        Map<UUID, List<MediaResponse>> mediaByPost = new HashMap<>();
        for (PostMedia item :
                media.findByPostIdInOrderByPositionAsc(postIds)) {
            mediaByPost.computeIfAbsent(item.getPostId(),
                key -> new java.util.ArrayList<>())
                .add(MediaResponse.from(item));
        }
        Map<UUID, Profile> authors = new HashMap<>();
        profiles.findAllById(batch.stream().map(Post::getAuthorId)
            .collect(Collectors.toSet()))
            .forEach(p -> authors.put(p.getId(), p));
        Map<UUID, Company> companyById = new HashMap<>();
        companies.findAllById(batch.stream().map(Post::getCompanyId)
            .filter(id -> id != null).collect(Collectors.toSet()))
            .forEach(c -> companyById.put(c.getId(), c));
        Map<UUID, String> myReactions = new HashMap<>();
        Set<UUID> saved = new HashSet<>();
        if (viewerId != null) {
            reactions.findByIdProfileIdAndIdPostIdIn(viewerId, postIds)
                .forEach(r -> myReactions.put(r.getId().getPostId(),
                    r.getKind()));
            saved.addAll(jdbc.queryForList("""
                select post_id from saves
                where profile_id = ? and post_id is not null
                """, UUID.class, viewerId));
        }
        return batch.stream().map(post -> new PostResponse(
            post.getId(),
            ProfileSummary.from(authors.get(post.getAuthorId())),
            CompanySummary.from(post.getCompanyId() == null ? null
                : companyById.get(post.getCompanyId())),
            ContentSupport.blankToNull(post.getBody()),
            post.getAudience(), post.isCommentsEnabled(),
            mediaByPost.getOrDefault(post.getId(), List.of()),
            post.getReactionCount(), post.getCommentCount(),
            myReactions.get(post.getId()),
            saved.contains(post.getId()),
            post.getCreatedAt(), post.getEditedAt())).toList();
    }
}
