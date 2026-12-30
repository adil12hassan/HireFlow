package tech.arqyon.hireflow.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.FileSystemResource;

/** Guards the setting without which Supabase ES256 cookies get 401. */
class JwtAlgorithmConfigTest {

    @Test
    void mainConfigAcceptsSupabaseSigningAlgorithms() throws IOException {
        // Read by path: the test application.yml shadows the main one.
        var yaml = new YamlPropertySourceLoader().load("main",
            new FileSystemResource("src/main/resources/application.yml"));
        assertEquals("ES256,RS256", yaml.getFirst().getProperty(
            "spring.security.oauth2.resourceserver.jwt.jws-algorithms"));
    }
}
