package tech.arqyon.hireflow.search;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SearchDtos {

    private SearchDtos() {
    }

    public record PersonItem(UUID id, String slug, String fullName,
                             String headline, String location,
                             String avatarPath) {
    }

    public record JobItem(UUID id, String title, String companyName,
                          String location, String workplace,
                          String jobType, Instant publishedAt,
                          Instant expiresAt) {
    }

    public record CompanyItem(UUID id, String slug, String name,
                              String tagline, String industry,
                              String logoPath) {
    }

    public record PostItem(UUID id, UUID authorId, String authorName,
                           String body, String audience,
                           Instant createdAt, int reactionCount,
                           int commentCount) {
    }

    public record SearchResponse(String query, String type,
                                 List<PersonItem> people,
                                 List<JobItem> jobs,
                                 List<CompanyItem> companies,
                                 List<PostItem> posts,
                                 int page, int size) {
    }

    public record Suggestion(String type, UUID id, String label,
                             String sublabel) {
    }

    public record SuggestionsResponse(List<Suggestion> suggestions) {
    }
}
