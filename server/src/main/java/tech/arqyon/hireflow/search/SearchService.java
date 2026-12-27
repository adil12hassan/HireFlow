package tech.arqyon.hireflow.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.search.SearchDtos.SearchResponse;
import tech.arqyon.hireflow.search.SearchDtos.Suggestion;
import tech.arqyon.hireflow.search.SearchDtos.SuggestionsResponse;

/** One search across people, jobs, companies and posts. */
@Service
public class SearchService {

    private static final Set<String> TYPES =
        Set.of("all", "people", "jobs", "companies", "posts");

    private final SearchRepository search;
    private final ProfileRepository profiles;

    public SearchService(SearchRepository search,
                         ProfileRepository profiles) {
        this.search = search;
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public SearchResponse search(UUID userId, String rawQuery,
                                 String rawType, int page, int size) {
        requireProfile(userId);
        String q = requireQuery(rawQuery);
        String type = rawType == null ? "all" : rawType.trim();
        if (!TYPES.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_type",
                "Type must be all, people, jobs, companies or posts.");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        int offset = safePage * safeSize;
        return new SearchResponse(q, type,
            wants(type, "people")
                ? search.people(userId, q, safeSize, offset) : List.of(),
            wants(type, "jobs")
                ? search.jobs(q, safeSize, offset) : List.of(),
            wants(type, "companies")
                ? search.companies(q, safeSize, offset) : List.of(),
            wants(type, "posts")
                ? search.posts(userId, q, safeSize, offset) : List.of(),
            safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public SuggestionsResponse suggestions(UUID userId,
                                           String rawQuery) {
        requireProfile(userId);
        String q = requireQuery(rawQuery);
        List<Suggestion> out = new ArrayList<>();
        search.people(userId, q, 3, 0).forEach(person -> out.add(
            new Suggestion("person", person.id(), person.fullName(),
                person.headline())));
        search.jobs(q, 3, 0).forEach(job -> out.add(
            new Suggestion("job", job.id(), job.title(),
                job.companyName())));
        search.companies(q, 2, 0).forEach(company -> out.add(
            new Suggestion("company", company.id(), company.name(),
                company.industry())));
        return new SuggestionsResponse(
            out.stream().limit(8).toList());
    }

    private boolean wants(String type, String section) {
        return "all".equals(type) || section.equals(type);
    }

    private String requireQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "empty_query", "Search query is required.");
        }
        return rawQuery.trim();
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }
}
