package tech.arqyon.hireflow.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;

class SearchServiceTest {

    private final SearchRepository search =
        mock(SearchRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final SearchService service =
        new SearchService(search, profiles);
    private final UUID me = UUID.randomUUID();

    @Test
    void emptyQueryRejected() {
        when(profiles.existsById(me)).thenReturn(true);

        assertThatThrownBy(() -> service.search(me, "  ", "all", 0, 20))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("required");
        verify(search, never()).people(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void typeFilterOnlyQueriesThatSectionAndCapsSize() {
        when(profiles.existsById(me)).thenReturn(true);
        when(search.people(me, "adil", 50, 0)).thenReturn(List.of());

        var response = service.search(me, "adil", "people", 0, 500);

        assertThat(response.size()).isEqualTo(50);
        assertThat(response.jobs()).isEmpty();
        verify(search).people(me, "adil", 50, 0);
        verify(search, never()).jobs(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void sqlKeepsVisibilityAndBlockRulesInsideQueries() {
        // Contract: rules must stay in SQL, not after-filtering.
        assertThat(SearchRepository.PEOPLE_SQL)
            .contains("p.is_public")
            .contains("from blocks");
        assertThat(SearchRepository.JOBS_SQL)
            .contains("j.status = 'open'")
            .contains("j.expires_at > now()");
        assertThat(SearchRepository.POSTS_SQL)
            .contains("po.audience = 'public'")
            .contains("cn.status = 'accepted'")
            .contains("from blocks");
        assertThat(SearchRepository.COMPANIES_SQL)
            .contains("deleted_at is null");
    }
}
