package tech.arqyon.hireflow.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Real server, real HTTP, fake Supabase signing ES256 tokens: log in,
 * then call /api/v1/me with the cookie the login returned.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LoginSessionFlowTest {

    private static HttpServer supabase;
    private static String base;

    @LocalServerPort
    private int port;

    @MockitoBean
    private ProfileRepository profiles;

    @DynamicPropertySource
    static void fakeSupabase(DynamicPropertyRegistry registry) throws Exception {
        ECKey key = new ECKeyGenerator(Curve.P_256)
            .keyID("test").algorithm(JWSAlgorithm.ES256).generate();
        supabase = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + supabase.getAddress().getPort();
        String issuer = base + "/auth/v1";

        SignedJWT jwt = new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("test").build(),
            new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(UUID.randomUUID().toString())
                .expirationTime(new Date(System.currentTimeMillis() + 3_600_000))
                .build());
        jwt.sign(new ECDSASigner(key));

        String keys = new JWKSet(key.toPublicJWK()).toString();
        String tokens = "{\"access_token\":\"" + jwt.serialize()
            + "\",\"refresh_token\":\"r\",\"expires_in\":3600}";
        supabase.createContext("/auth/v1/.well-known/jwks.json",
            exchange -> json(exchange, keys));
        supabase.createContext("/auth/v1/token",
            exchange -> json(exchange, tokens));
        supabase.start();

        registry.add("hireflow.supabase.url", () -> base);
        registry.add("hireflow.cookies.secure", () -> "false");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
            () -> issuer);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
            () -> issuer + "/.well-known/jwks.json");
        registry.add("spring.security.oauth2.resourceserver.jwt.jws-algorithms",
            () -> "ES256,RS256");
    }

    private static void json(HttpExchange exchange, String body)
            throws IOException {
        exchange.getRequestBody().readAllBytes();
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @AfterAll
    static void stop() {
        supabase.stop(0);
    }

    @Test
    void loginCookieAuthenticatesTheNextRequest() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        String api = "http://localhost:" + port + "/api/v1";

        HttpResponse<String> login = client.send(
            HttpRequest.newBuilder(URI.create(api + "/auth/login"))
                .header("Content-Type", "application/json")
                .header("Origin", "http://localhost:3000")
                .POST(HttpRequest.BodyPublishers.ofString(
                    "{\"email\":\"a@b.com\",\"password\":\"password123\"}"))
                .build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode(), login.body());
        List<String> cookies = login.headers().allValues("set-cookie");
        assertEquals(2, cookies.size());

        HttpResponse<String> me = client.send(
            HttpRequest.newBuilder(URI.create(api + "/me"))
                .header("Cookie", cookies.getFirst().split(";")[0])
                .build(),
            HttpResponse.BodyHandlers.ofString());
        // 404 = signed in, no profile yet. 401 would be the bug.
        assertEquals(404, me.statusCode(),
            me.body() + " " + me.headers().map());
    }
}
