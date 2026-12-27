package tech.arqyon.hireflow.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyMemberRepository;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.content.ContentDtos.CreateCommentRequest;
import tech.arqyon.hireflow.content.ContentDtos.CreatePostRequest;
import tech.arqyon.hireflow.content.ContentDtos.ReactionRequest;
import tech.arqyon.hireflow.content.ContentDtos.SaveRequest;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.network.BlockRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

class FeedServiceTest {

    private final PostRepository posts = mock(PostRepository.class);
    private final PostMediaRepository media =
        mock(PostMediaRepository.class);
    private final ReactionRepository reactions =
        mock(ReactionRepository.class);
    private final CommentRepository comments =
        mock(CommentRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final CompanyRepository companies =
        mock(CompanyRepository.class);
    private final CompanyMemberRepository members =
        mock(CompanyMemberRepository.class);
    private final BlockRepository blocks = mock(BlockRepository.class);
    private final ConnectionRepository connections =
        mock(ConnectionRepository.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final JobRepository jobs = mock(JobRepository.class);

    private final PostService postService = new PostService(posts, media,
        reactions, profiles, companies, members, blocks, connections,
        jdbc);
    private final tech.arqyon.hireflow.notifications.NotificationService
        notifications = mock(
            tech.arqyon.hireflow.notifications.NotificationService.class);
    private final ReactionService reactionService = new ReactionService(
        posts, reactions, profiles, blocks, connections, notifications);
    private final CommentService commentService = new CommentService(
        comments, posts, profiles, blocks, connections, notifications);
    private final SaveService saveService = new SaveService(jdbc, posts,
        jobs, profiles, blocks, connections);

    private final UUID me = UUID.randomUUID();
    private final UUID author = UUID.randomUUID();

    private Post post(String audience, boolean commentsEnabled)
            throws Exception {
        Post post = new Post(author, null, "hello", audience,
            commentsEnabled);
        Field id = Post.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(post, UUID.randomUUID());
        return post;
    }

    private void stubViewer() {
        when(profiles.existsById(me)).thenReturn(true);
        when(blocks.existsBetween(me, author)).thenReturn(false);
    }

    @Test
    void connectionsAudienceHiddenFromNonConnection() throws Exception {
        stubViewer();
        Post post = post("connections", true);
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));
        when(connections.findPair(me, author)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postService.get(me, post.getId()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void blockedAuthorHidden() throws Exception {
        when(profiles.existsById(me)).thenReturn(true);
        when(blocks.existsBetween(me, author)).thenReturn(true);
        Post post = post("public", true);
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> postService.get(me, post.getId()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void firstReactionIncrementsCount() throws Exception {
        stubViewer();
        Post post = post("public", true);
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));
        when(reactions.findByIdPostIdAndIdProfileId(post.getId(), me))
            .thenReturn(Optional.empty());
        when(reactions.save(any(Reaction.class)))
            .thenAnswer(inv -> inv.getArgument(0));
        when(profiles.findById(me)).thenReturn(Optional.of(
            new Profile(me, "me", "Me")));

        reactionService.react(me, post.getId(),
            new ReactionRequest("like"));

        verify(posts).incrementReactionCount(post.getId());
    }

    @Test
    void changingReactionKindKeepsCount() throws Exception {
        stubViewer();
        Post post = post("public", true);
        Reaction existing = new Reaction(post.getId(), me, "like");
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));
        when(reactions.findByIdPostIdAndIdProfileId(post.getId(), me))
            .thenReturn(Optional.of(existing));
        when(reactions.save(any(Reaction.class)))
            .thenAnswer(inv -> inv.getArgument(0));
        when(profiles.findById(me)).thenReturn(Optional.of(
            new Profile(me, "me", "Me")));

        var response = reactionService.react(me, post.getId(),
            new ReactionRequest("celebrate"));

        assertThat(response.kind()).isEqualTo("celebrate");
        verify(posts, never()).incrementReactionCount(any());
    }

    @Test
    void commentsDisabledRejectsOthersButNotAuthor() throws Exception {
        stubViewer();
        Post post = post("public", false);
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> commentService.create(me, post.getId(),
                new CreateCommentRequest("nice", null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(api.code()).isEqualTo("comments_disabled");
            });

        when(profiles.existsById(author)).thenReturn(true);
        when(comments.save(any(Comment.class)))
            .thenAnswer(inv -> inv.getArgument(0));
        when(profiles.findById(author)).thenReturn(Optional.of(
            new Profile(author, "author", "Author")));
        commentService.create(author, post.getId(),
            new CreateCommentRequest("my own note", null));
        verify(posts).incrementCommentCount(post.getId());
    }

    @Test
    void replyToReplyIsInvalidParent() throws Exception {
        stubViewer();
        Post post = post("public", true);
        Comment reply = new Comment(post.getId(), author,
            UUID.randomUUID(), "a reply");
        Field id = Comment.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(reply, UUID.randomUUID());
        when(posts.findById(post.getId())).thenReturn(Optional.of(post));
        when(comments.findById(reply.getId()))
            .thenReturn(Optional.of(reply));

        assertThatThrownBy(() -> commentService.create(me, post.getId(),
                new CreateCommentRequest("nested", reply.getId())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_parent"));
    }

    @Test
    void saveRequiresExactlyOneTarget() {
        assertThatThrownBy(() -> saveService.save(me,
                new SaveRequest(UUID.randomUUID(), UUID.randomUUID())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_target"));
        assertThatThrownBy(() -> saveService.save(me,
                new SaveRequest(null, null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_target"));
    }

    @Test
    void feedDelegatesWithCappedPageSize() {
        when(profiles.existsById(me)).thenReturn(true);
        Page<Post> empty = new PageImpl<>(List.of());
        when(posts.feed(eq(me), any(Pageable.class))).thenReturn(empty);

        postService.feed(me, 0, 500);

        ArgumentCaptor<Pageable> captor =
            ArgumentCaptor.forClass(Pageable.class);
        verify(posts).feed(eq(me), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(50);
    }

    @Test
    void emptyPostRejected() {
        when(profiles.existsById(me)).thenReturn(true);

        assertThatThrownBy(() -> postService.create(me,
                new CreatePostRequest("  ", null, null, null, List.of())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("empty_post"));
    }
}
