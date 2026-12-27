package tech.arqyon.hireflow.search;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.search.SearchDtos.SearchResponse;
import tech.arqyon.hireflow.search.SearchDtos.SuggestionsResponse;

@RestController
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/api/v1/search")
    SearchResponse search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return searchService.search(userId(jwt), q, type, page, size);
    }

    @GetMapping("/api/v1/search/suggestions")
    SuggestionsResponse suggestions(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String q) {
        return searchService.suggestions(userId(jwt), q);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
