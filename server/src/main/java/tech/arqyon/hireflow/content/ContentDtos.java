package tech.arqyon.hireflow.content;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.arqyon.hireflow.company.Company;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.jobs.Job;

public final class ContentDtos {

    private ContentDtos() {
    }

    public record PageResponse<T>(List<T> items, int page, int size,
                                  long total) {
    }

    public record ProfileSummary(UUID id, String slug, String fullName,
                                 String headline, String avatarPath) {

        static ProfileSummary from(Profile p) {
            return p == null ? null : new ProfileSummary(p.getId(),
                p.getSlug(), p.getFullName(), p.getHeadline(),
                p.getAvatarPath());
        }
    }

    public record CompanySummary(UUID id, String slug, String name,
                                 String logoPath) {

        static CompanySummary from(Company c) {
            return c == null ? null : new CompanySummary(c.getId(),
                c.getSlug(), c.getName(), c.getLogoPath());
        }
    }

    /**
     * Media metadata for an already-uploaded storage path. Upload to
     * Supabase Storage is a later section.
     */
    public record MediaRequest(
            @NotBlank @Size(max = 500) String storagePath,
            @NotBlank
            @Pattern(regexp = "image/jpeg|image/png|image/webp|image/gif")
            String mime,
            @Positive Integer width,
            @Positive Integer height,
            @Size(max = 300) String altText) {
    }

    public record MediaResponse(UUID id, String storagePath, String mime,
                                Integer width, Integer height,
                                String altText, short position) {

        static MediaResponse from(PostMedia m) {
            return new MediaResponse(m.getId(), m.getStoragePath(),
                m.getMime(), m.getWidth(), m.getHeight(), m.getAltText(),
                m.getPosition());
        }
    }

    public record CreatePostRequest(
            @Size(max = 3000) String body,
            UUID companyId,
            @Pattern(regexp = "public|connections") String audience,
            Boolean commentsEnabled,
            @Valid @Size(max = 9) List<MediaRequest> media) {
    }

    public record UpdatePostRequest(
            @Size(max = 3000) String body,
            @Pattern(regexp = "public|connections") String audience,
            Boolean commentsEnabled) {
    }

    public record PostResponse(
            UUID id, ProfileSummary author, CompanySummary company,
            String body, String audience, boolean commentsEnabled,
            List<MediaResponse> media, int reactionCount,
            int commentCount, String myReaction, boolean savedByMe,
            Instant createdAt, Instant editedAt) {
    }

    public record ReactionRequest(
            @NotBlank
            @Pattern(regexp = "like|celebrate|support|insightful")
            String kind) {
    }

    public record ReactionResponse(ProfileSummary profile, String kind,
                                   Instant createdAt) {
    }

    public record CreateCommentRequest(
            @NotBlank @Size(max = 2000) String body,
            UUID parentId) {
    }

    public record UpdateCommentRequest(
            @NotBlank @Size(max = 2000) String body) {
    }

    public record CommentResponse(
            UUID id, UUID postId, UUID parentId, ProfileSummary author,
            String body, Instant createdAt, Instant editedAt) {

        static CommentResponse from(Comment c, Profile author) {
            return new CommentResponse(c.getId(), c.getPostId(),
                c.getParentId(), ProfileSummary.from(author), c.getBody(),
                c.getCreatedAt(), c.getEditedAt());
        }
    }

    public record SaveRequest(UUID postId, UUID jobId) {
    }

    public record SavedPostSummary(
            UUID id, UUID authorId, UUID companyId, String body,
            int reactionCount, int commentCount, Instant createdAt,
            Instant savedAt) {

        static SavedPostSummary from(Post p, Instant savedAt) {
            String body = p.getBody();
            return new SavedPostSummary(p.getId(), p.getAuthorId(),
                p.getCompanyId(),
                body == null || body.isBlank() ? null : body,
                p.getReactionCount(), p.getCommentCount(),
                p.getCreatedAt(), savedAt);
        }
    }

    public record SavedJobSummary(
            UUID id, UUID companyId, String title, String status,
            Instant savedAt) {

        static SavedJobSummary from(Job j, Instant savedAt) {
            return new SavedJobSummary(j.getId(), j.getCompanyId(),
                j.getTitle(), j.getStatus(), savedAt);
        }
    }

    public record SaveResponse(SavedPostSummary post,
                               SavedJobSummary job, Instant savedAt) {
    }

    public record MySavesResponse(List<SavedPostSummary> posts,
                                  List<SavedJobSummary> jobs) {
    }
}
