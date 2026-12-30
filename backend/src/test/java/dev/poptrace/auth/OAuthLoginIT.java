package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class OAuthLoginIT extends OAuthIntegrationSupport {

    private static final Instant LONG_AGO = Instant.parse("2020-01-01T00:00:00Z");

    @Test
    void firstGoogleLoginCreatesOneUserFromProviderClaims() throws Exception {
        String subject = "google-sub-" + UUID.randomUUID();
        int tokenRequestsBefore = PROVIDER.tokenRequestCount();

        MvcResult result =
                signInWithGoogle(Map.of("sub", subject, "email", "ada.fake@example.test", "name", "Ada Fake"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        assertThat(isAuthenticated(result)).isTrue();
        assertThat(PROVIDER.tokenRequestCount()).isEqualTo(tokenRequestsBefore + 1);
        List<Map<String, Object>> rows = usersWith("google", subject);
        assertThat(rows).hasSize(1);
        Map<String, Object> row = rows.getFirst();
        assertThat(row.get("id")).isInstanceOf(UUID.class);
        assertThat(row.get("email")).isEqualTo("ada.fake@example.test");
        assertThat(row.get("display_name")).isEqualTo("Ada Fake");
        assertThat(row.get("time_zone")).isEqualTo("UTC");
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("last_login_at")).isNotNull();
    }

    @Test
    void firstGitHubLoginCreatesOneUserKeyedByNumericId() throws Exception {
        long gitHubId = randomGitHubId();

        MvcResult result = signInWithGitHub(
                Map.of("id", gitHubId, "login", "octo-fake", "email", "octo.fake@example.test", "name", "Octo Fake"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        assertThat(isAuthenticated(result)).isTrue();
        List<Map<String, Object>> rows = usersWith("github", Long.toString(gitHubId));
        assertThat(rows).hasSize(1);
        Map<String, Object> row = rows.getFirst();
        assertThat(row.get("email")).isEqualTo("octo.fake@example.test");
        assertThat(row.get("display_name")).isEqualTo("Octo Fake");
        assertThat(row.get("time_zone")).isEqualTo("UTC");
    }

    @Test
    void secondGoogleLoginUpdatesTheSameUser() throws Exception {
        String subject = "google-sub-" + UUID.randomUUID();
        signInWithGoogle(Map.of("sub", subject, "email", "old.fake@example.test", "name", "Old Name"));
        Map<String, Object> first = usersWith("google", subject).getFirst();
        jdbc.update(
                "UPDATE app_user SET last_login_at = ? WHERE provider = 'google' AND provider_subject = ?",
                Timestamp.from(LONG_AGO),
                subject);

        MvcResult result =
                signInWithGoogle(Map.of("sub", subject, "email", "new.fake@example.test", "name", "New Name"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        List<Map<String, Object>> rows = usersWith("google", subject);
        assertThat(rows).hasSize(1);
        Map<String, Object> second = rows.getFirst();
        assertThat(second.get("id")).isEqualTo(first.get("id"));
        assertThat(second.get("created_at")).isEqualTo(first.get("created_at"));
        assertThat(((Timestamp) second.get("last_login_at")).toInstant()).isAfter(LONG_AGO);
        assertThat(second.get("email")).isEqualTo("new.fake@example.test");
        assertThat(second.get("display_name")).isEqualTo("New Name");
    }

    @Test
    void secondGitHubLoginUpdatesTheSameUser() throws Exception {
        long gitHubId = randomGitHubId();
        signInWithGitHub(Map.of("id", gitHubId, "login", "octo-old", "email", "old.octo@example.test", "name", "Old"));
        Map<String, Object> first = usersWith("github", Long.toString(gitHubId)).getFirst();
        jdbc.update(
                "UPDATE app_user SET last_login_at = ? WHERE provider = 'github' AND provider_subject = ?",
                Timestamp.from(LONG_AGO),
                Long.toString(gitHubId));

        signInWithGitHub(Map.of("id", gitHubId, "login", "octo-new", "email", "new.octo@example.test", "name", "New"));

        List<Map<String, Object>> rows = usersWith("github", Long.toString(gitHubId));
        assertThat(rows).hasSize(1);
        Map<String, Object> second = rows.getFirst();
        assertThat(second.get("id")).isEqualTo(first.get("id"));
        assertThat(((Timestamp) second.get("last_login_at")).toInstant()).isAfter(LONG_AGO);
        assertThat(second.get("email")).isEqualTo("new.octo@example.test");
        assertThat(second.get("display_name")).isEqualTo("New");
    }

    @Test
    void sameEmailFromGoogleAndGitHubCreatesTwoUsers() throws Exception {
        String email = "shared-" + UUID.randomUUID() + "@example.test";

        signInWithGoogle(Map.of("sub", "google-sub-" + UUID.randomUUID(), "email", email, "name", "Sam Fake"));
        signInWithGitHub(Map.of("id", randomGitHubId(), "login", "sam-fake", "email", email, "name", "Sam Fake"));

        List<Map<String, Object>> rows = jdbc.queryForList("SELECT id, provider FROM app_user WHERE email = ?", email);
        assertThat(rows).hasSize(2);
        assertThat(rows).extracting(row -> row.get("provider")).containsExactlyInAnyOrder("google", "github");
        assertThat(rows.get(0).get("id")).isNotEqualTo(rows.get(1).get("id"));
    }

    @Test
    void sameSubjectValueFromBothProvidersCreatesTwoUsers() throws Exception {
        long sharedValue = randomGitHubId();

        signInWithGoogle(Map.of("sub", Long.toString(sharedValue), "email", "g.fake@example.test", "name", "G Fake"));
        signInWithGitHub(
                Map.of("id", sharedValue, "login", "gh-fake", "email", "gh.fake@example.test", "name", "GH Fake"));

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT provider FROM app_user WHERE provider_subject = ?", Long.toString(sharedValue));
        assertThat(rows).extracting(row -> row.get("provider")).containsExactlyInAnyOrder("google", "github");
    }

    @Test
    void googleLoginWithoutSubjectIsRejected() throws Exception {
        String email = "nosub-" + UUID.randomUUID() + "@example.test";

        MvcResult result = signInWithGoogle(Map.of("email", email, "name", "No Subject"));

        assertThat(result.getResponse().getRedirectedUrl()).isNotEqualTo(APP_BASE_URL);
        assertThat(isAuthenticated(result)).isFalse();
        assertThat(countUsersWithEmail(email)).isZero();
    }

    @Test
    void gitHubLoginWithoutIdIsRejected() throws Exception {
        String email = "noid-" + UUID.randomUUID() + "@example.test";

        MvcResult result = signInWithGitHub(Map.of("login", "no-id-fake", "email", email, "name", "No Id"));

        assertThat(result.getResponse().getRedirectedUrl()).isNotEqualTo(APP_BASE_URL);
        assertThat(isAuthenticated(result)).isFalse();
        assertThat(countUsersWithEmail(email)).isZero();
    }

    private List<Map<String, Object>> usersWith(String provider, String subject) {
        return jdbc.queryForList(
                "SELECT id, email, display_name, time_zone, created_at, last_login_at FROM app_user"
                        + " WHERE provider = ? AND provider_subject = ?",
                provider,
                subject);
    }

    private int countUsersWithEmail(String email) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email = ?", Integer.class, email);
        return count == null ? 0 : count;
    }

    private static long randomGitHubId() {
        return ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L);
    }
}
