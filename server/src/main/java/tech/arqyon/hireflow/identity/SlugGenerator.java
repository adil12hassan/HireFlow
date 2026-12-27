package tech.arqyon.hireflow.identity;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Builds public profile slugs like adil-hassan, adil-hassan-2. */
@Component
public class SlugGenerator {

    private static final Set<String> RESERVED = Set.of(
        "admin", "api", "login", "signup", "settings", "jobs",
        "company", "companies", "search", "messages", "notifications",
        "hireflow", "arqyon", "support", "help", "about");

    public String baseSlug(String fullName) {
        String normalized = Normalizer.normalize(fullName, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        if (normalized.length() > 50) {
            normalized = normalized.substring(0, 50).replaceAll("-+$", "");
        }
        if (normalized.length() < 3 || RESERVED.contains(normalized)) {
            normalized = normalized.isEmpty() ? "member" : normalized + "-member";
        }
        return normalized;
    }

    public String withSuffix(String base, int suffix) {
        return suffix <= 1 ? base : base + "-" + suffix;
    }
}
