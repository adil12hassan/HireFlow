package tech.arqyon.hireflow.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SlugGeneratorTest {

    private final SlugGenerator slugs = new SlugGenerator();

    @Test
    void buildsCleanSlugFromName() {
        assertThat(slugs.baseSlug("Syed Adil Hassan"))
            .isEqualTo("syed-adil-hassan");
    }

    @Test
    void stripsAccentsAndSymbols() {
        assertThat(slugs.baseSlug("José  O'Neil!!"))
            .isEqualTo("jose-o-neil");
    }

    @Test
    void reservedWordsGetSuffix() {
        assertThat(slugs.baseSlug("Admin")).isEqualTo("admin-member");
    }

    @Test
    void suffixStartsAtTwo() {
        assertThat(slugs.withSuffix("adil-hassan", 1)).isEqualTo("adil-hassan");
        assertThat(slugs.withSuffix("adil-hassan", 2)).isEqualTo("adil-hassan-2");
    }
}
