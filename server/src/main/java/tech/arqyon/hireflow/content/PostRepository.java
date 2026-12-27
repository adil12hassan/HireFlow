package tech.arqyon.hireflow.content;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, UUID> {

    /**
     * Chronological feed: my posts, accepted connections' posts,
     * followed profiles' posts and followed companies' posts.
     * Audience and block rules are applied here so hidden posts never
     * reach the service. Native SQL because follows has no entity.
     */
    @Query(value = """
        select p.* from posts p
        where p.deleted_at is null
          and not exists (
              select 1 from blocks b
              where (b.blocker_id = :me and b.blocked_id = p.author_id)
                 or (b.blocker_id = p.author_id and b.blocked_id = :me))
          and (p.author_id = :me
               or exists (
                   select 1 from connections c
                   where c.status = 'accepted'
                     and ((c.requester_id = :me
                           and c.addressee_id = p.author_id)
                       or (c.addressee_id = :me
                           and c.requester_id = p.author_id)))
               or exists (
                   select 1 from follows f
                   where f.follower_id = :me
                     and (f.target_profile_id = p.author_id
                          or (p.company_id is not null
                              and f.target_company_id = p.company_id))))
          and (p.audience = 'public'
               or p.author_id = :me
               or exists (
                   select 1 from connections c2
                   where c2.status = 'accepted'
                     and ((c2.requester_id = :me
                           and c2.addressee_id = p.author_id)
                       or (c2.addressee_id = :me
                           and c2.requester_id = p.author_id))))
        order by p.created_at desc, p.id desc
        """,
        countQuery = """
        select count(*) from posts p
        where p.deleted_at is null
          and not exists (
              select 1 from blocks b
              where (b.blocker_id = :me and b.blocked_id = p.author_id)
                 or (b.blocker_id = p.author_id and b.blocked_id = :me))
          and (p.author_id = :me
               or exists (
                   select 1 from connections c
                   where c.status = 'accepted'
                     and ((c.requester_id = :me
                           and c.addressee_id = p.author_id)
                       or (c.addressee_id = :me
                           and c.requester_id = p.author_id)))
               or exists (
                   select 1 from follows f
                   where f.follower_id = :me
                     and (f.target_profile_id = p.author_id
                          or (p.company_id is not null
                              and f.target_company_id = p.company_id))))
          and (p.audience = 'public'
               or p.author_id = :me
               or exists (
                   select 1 from connections c2
                   where c2.status = 'accepted'
                     and ((c2.requester_id = :me
                           and c2.addressee_id = p.author_id)
                       or (c2.addressee_id = :me
                           and c2.requester_id = p.author_id))))
        """,
        nativeQuery = true)
    Page<Post> feed(@Param("me") UUID me, Pageable pageable);

    Page<Post> findByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDesc(
        UUID authorId, Pageable pageable);

    Page<Post> findByAuthorIdAndAudienceAndDeletedAtIsNullOrderByCreatedAtDesc(
        UUID authorId, String audience, Pageable pageable);

    Page<Post> findByCompanyIdAndAudienceAndDeletedAtIsNullOrderByCreatedAtDesc(
        UUID companyId, String audience, Pageable pageable);

    @Modifying
    @Query("update Post p set p.reactionCount = p.reactionCount + 1 "
        + "where p.id = :id")
    void incrementReactionCount(@Param("id") UUID id);

    @Modifying
    @Query("update Post p set p.reactionCount = "
        + "case when p.reactionCount > 0 then p.reactionCount - 1 else 0 end "
        + "where p.id = :id")
    void decrementReactionCount(@Param("id") UUID id);

    @Modifying
    @Query("update Post p set p.commentCount = p.commentCount + 1 "
        + "where p.id = :id")
    void incrementCommentCount(@Param("id") UUID id);

    @Modifying
    @Query("update Post p set p.commentCount = "
        + "case when p.commentCount > 0 then p.commentCount - 1 else 0 end "
        + "where p.id = :id")
    void decrementCommentCount(@Param("id") UUID id);
}
