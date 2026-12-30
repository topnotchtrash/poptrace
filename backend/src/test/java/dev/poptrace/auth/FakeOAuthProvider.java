package dev.poptrace.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.util.JSONObjectUtils;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Stands in for Google and GitHub during tests. It serves the token, user-info and JWK set
 * endpoints the backend calls server to server; the browser-facing authorization pages are
 * never contacted because tests do not follow redirects. The RSA signing key is generated at
 * runtime, so no key material is committed.
 */
final class FakeOAuthProvider {

    static final String GOOGLE_ISSUER = "https://accounts.google.com";
    static final String GOOGLE_CLIENT_ID = "test-google-client-id";

    private static final FakeOAuthProvider SHARED = new FakeOAuthProvider();

    private final HttpServer server;
    private final RSAKey signingKey;
    private final AtomicInteger tokenRequests = new AtomicInteger();

    private volatile Map<String, Object> nextGoogleClaims = Map.of();
    private volatile String nextGoogleNonce = "";
    private volatile Map<String, Object> nextGitHubUser = Map.of();
    private volatile String lastAccessToken = "";
    private volatile String lastIdToken = "";
    private volatile String lastResponseMarker = "";

    private FakeOAuthProvider() {
        try {
            signingKey = new RSAKeyGenerator(2048).keyID("fake-key").generate();
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not create fake signing key", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/google/token", this::googleToken);
        server.createContext("/google/userinfo", this::googleUserInfo);
        server.createContext("/google/jwks", this::googleJwks);
        server.createContext("/github/token", this::gitHubToken);
        server.createContext("/github/user", this::gitHubUser);
        server.start();
    }

    static FakeOAuthProvider shared() {
        return SHARED;
    }

    /** Points the backend's server-to-server OAuth calls at this fake. */
    void registerProperties(DynamicPropertyRegistry registry) {
        String base = "http://" + server.getAddress().getHostString() + ":"
                + server.getAddress().getPort();
        String prefix = "spring.security.oauth2.client.provider.";
        registry.add(prefix + "google.token-uri", () -> base + "/google/token");
        registry.add(prefix + "google.user-info-uri", () -> base + "/google/userinfo");
        registry.add(prefix + "google.jwk-set-uri", () -> base + "/google/jwks");
        registry.add(prefix + "github.token-uri", () -> base + "/github/token");
        registry.add(prefix + "github.user-info-uri", () -> base + "/github/user");
    }

    /**
     * The next Google login returns an ID token and user info with these claims. Leave out
     * "sub" to simulate a provider that sends no subject.
     */
    void prepareGoogleLogin(Map<String, Object> claims, String nonce) {
        nextGoogleClaims = Map.copyOf(claims);
        nextGoogleNonce = nonce;
    }

    /** The next GitHub login returns this user object. Leave out "id" to send no subject. */
    void prepareGitHubLogin(Map<String, Object> user) {
        nextGitHubUser = Map.copyOf(user);
    }

    int tokenRequestCount() {
        return tokenRequests.get();
    }

    String lastAccessToken() {
        return lastAccessToken;
    }

    String lastIdToken() {
        return lastIdToken;
    }

    /** A value present only in the raw provider user-info response, never stored by us. */
    String lastResponseMarker() {
        return lastResponseMarker;
    }

    private void googleToken(HttpExchange exchange) throws IOException {
        drain(exchange);
        tokenRequests.incrementAndGet();
        lastAccessToken = "fake-google-access-token-" + UUID.randomUUID();
        lastIdToken = signIdToken(nextGoogleClaims, nextGoogleNonce);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("access_token", lastAccessToken);
        body.put("token_type", "Bearer");
        body.put("expires_in", 3600);
        body.put("scope", "openid email profile");
        body.put("id_token", lastIdToken);
        respondJson(exchange, body);
    }

    private void googleUserInfo(HttpExchange exchange) throws IOException {
        drain(exchange);
        lastResponseMarker = "provider-response-marker-" + UUID.randomUUID();
        Map<String, Object> body = new LinkedHashMap<>(nextGoogleClaims);
        body.put("fake_provider_marker", lastResponseMarker);
        respondJson(exchange, body);
    }

    private void googleJwks(HttpExchange exchange) throws IOException {
        drain(exchange);
        respond(exchange, new JWKSet(signingKey.toPublicJWK()).toString());
    }

    private void gitHubToken(HttpExchange exchange) throws IOException {
        drain(exchange);
        tokenRequests.incrementAndGet();
        lastAccessToken = "fake-github-access-token-" + UUID.randomUUID();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("access_token", lastAccessToken);
        body.put("token_type", "Bearer");
        body.put("scope", "read:user,user:email");
        respondJson(exchange, body);
    }

    private void gitHubUser(HttpExchange exchange) throws IOException {
        drain(exchange);
        lastResponseMarker = "provider-response-marker-" + UUID.randomUUID();
        Map<String, Object> body = new LinkedHashMap<>(nextGitHubUser);
        body.put("fake_provider_marker", lastResponseMarker);
        respondJson(exchange, body);
    }

    private String signIdToken(Map<String, Object> claims, String nonce) {
        Instant now = Instant.now();
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(GOOGLE_ISSUER)
                .audience(GOOGLE_CLIENT_ID)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .claim("nonce", nonce);
        claims.forEach(builder::claim);
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                builder.build());
        try {
            jwt.sign(new RSASSASigner(signingKey));
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not sign fake ID token", e);
        }
        return jwt.serialize();
    }

    private static void drain(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            in.readAllBytes();
        }
    }

    private static void respondJson(HttpExchange exchange, Map<String, Object> body) throws IOException {
        respond(exchange, JSONObjectUtils.toJSONString(body));
    }

    private static void respond(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
