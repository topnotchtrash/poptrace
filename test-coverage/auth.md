# Auth

Sign-in with Google or GitHub, user records, and which paths need authentication.

All tests here are integration tests against a real Postgres container. None of them call
Google or GitHub: `FakeOAuthProvider` (a small local HTTP server started by the tests) answers
the token, user-info and signing-key requests the backend makes, with a signing key generated
at test time. Each login goes through the real endpoints: the test opens
`/oauth2/authorization/<provider>`, reads the `state` (and for Google the `nonce`) from the
redirect, then calls `/login/oauth2/code/<provider>` with that state, exactly as a browser
would after the provider approved. This is how every login test covers 002-AC8.

Test settings (fake, not credentials): Google client id `test-google-client-id`, GitHub client
id `test-github-client-id`, `APP_BASE_URL` = `http://app.poptrace.test`.

## OAuthLoginIT (integration, real Postgres, fake OAuth provider)

| Test | Behaviour | Covers |
|---|---|---|
| `OAuthLoginIT#firstGoogleLoginCreatesOneUserFromProviderClaims` | Given no user with Google subject "google-sub-<random>", when that person signs in with Google (email "ada.fake@example.test", name "Ada Fake"), then the browser is sent to `http://app.poptrace.test`, the session is signed in, the backend asked the fake provider for a token exactly once, and exactly one `app_user` row exists for provider "google" and that subject, with a UUID id, that email and display name, time zone "UTC", and created and last-login times filled in. | 002-AC1, 002-AC8 |
| `OAuthLoginIT#firstGitHubLoginCreatesOneUserKeyedByNumericId` | Given no user with a random numeric GitHub id, when that person signs in with GitHub (login "octo-fake", email "octo.fake@example.test", name "Octo Fake"), then the browser is sent to `http://app.poptrace.test`, the session is signed in, and exactly one row exists for provider "github" with the numeric id stored as text, that email and display name, and time zone "UTC". | 002-AC1, 002-AC8 |
| `OAuthLoginIT#secondGoogleLoginUpdatesTheSameUser` | Given a Google user created by a first login (email "old.fake@example.test", name "Old Name") whose last-login time is then set to 2020-01-01, when the same subject signs in again with email "new.fake@example.test" and name "New Name", then there is still exactly one row for that subject, with the same id and creation time, a last-login time after 2020-01-01, and the new email and name. | 002-AC2 |
| `OAuthLoginIT#secondGitHubLoginUpdatesTheSameUser` | Given a GitHub user created by a first login (email "old.octo@example.test", name "Old") whose last-login time is then set to 2020-01-01, when the same GitHub id signs in again with email "new.octo@example.test" and name "New", then there is still exactly one row for that id, with the same user id, a last-login time after 2020-01-01, and the new email and name. | 002-AC2 |
| `OAuthLoginIT#sameEmailFromGoogleAndGitHubCreatesTwoUsers` | Given one random email "shared-<random>@example.test", when a person signs in with Google using that email and then with GitHub using the same email, then two rows have that email, one with provider "google" and one with "github", with different ids. | 002-AC3 |
| `OAuthLoginIT#sameSubjectValueFromBothProvidersCreatesTwoUsers` | Given one random number used as the Google subject and as the GitHub id, when a person signs in with each provider, then two rows have that subject value, one per provider. Users are keyed by provider and subject together, never by subject alone. | 002-AC3 |
| `OAuthLoginIT#googleLoginWithoutSubjectIsRejected` | Given Google sends an ID token with email "nosub-<random>@example.test" but no subject, when the login callback runs, then the browser is not sent to `http://app.poptrace.test`, the session is not signed in, and no row has that email. | 002-AC4 |
| `OAuthLoginIT#gitHubLoginWithoutIdIsRejected` | Given GitHub returns a user with email "noid-<random>@example.test" but no id, when the login callback runs, then the browser is not sent to `http://app.poptrace.test`, the session is not signed in, and no row has that email. | 002-AC4 |

## AccessRulesIT (integration, real Postgres)

| Test | Behaviour | Covers |
|---|---|---|
| `AccessRulesIT#healthIsPublic` | Given no sign-in, when `GET /actuator/health` is called, then the answer is 200. | 002-AC5 |
| `AccessRulesIT#gitHubAuthorizationStartRedirectsToGitHub` | Given no sign-in, when `GET /oauth2/authorization/github` is called, then the answer is a redirect to `https://github.com/login/oauth/authorize?...` carrying client id "test-github-client-id". | 002-AC5 |
| `AccessRulesIT#googleAuthorizationStartRedirectsToGoogle` | Given no sign-in, when `GET /oauth2/authorization/google` is called, then the answer is a redirect to `https://accounts.google.com/...` carrying client id "test-google-client-id". | 002-AC5 |
| `AccessRulesIT#errorPathIsNotBlockedByAuthentication` | Given no sign-in, when `GET /error` is called, then the answer is neither 401 nor 403. (The callback path `/login/oauth2/code/**` is shown to be public by every successful login in `OAuthLoginIT`, which reaches it without being signed in.) | 002-AC5 |
| `AccessRulesIT#everyOtherPathRequiresAuthentication` | Given no sign-in, when `GET` is called on each of `/`, `/login`, `/logout`, `/some/other/path`, `/actuator` and `/actuator/env`, then each answer is 401. In particular there is no built-in login or logout page. | 002-AC5 |
| `AccessRulesIT#unauthenticatedApiRequestGetsJson401` | Given no sign-in, when `GET /api/anything` is called, then the answer is 401 with a JSON object body, no `Location` header (no redirect), and nothing in the body that looks like internals ("exception", "trace", "dev.poptrace", "org.springframework", "java."). | 002-AC6 |
| `AccessRulesIT#unauthenticatedBrowserApiRequestGetsJson401NotRedirect` | Given no sign-in and a browser-style request asking for HTML, when `GET /api/anything` is called, then the answer is still 401 with a JSON body, no redirect and no internals. | 002-AC6 |
| `AccessRulesIT#unauthenticatedApiPostGetsJson401` | Given no sign-in, when `POST /api/anything` is sent with body `{}`, then the answer is 401 (not 403) with a JSON body, no redirect and no internals. | 002-AC6 |

## OAuthClientConfigIT (integration, real Postgres)

| Test | Behaviour | Covers |
|---|---|---|
| `OAuthClientConfigIT#googleClientComesFromEnvironmentWithOpenIdEmailProfileScopes` | Given `GOOGLE_CLIENT_ID` = "test-google-client-id" and `GOOGLE_CLIENT_SECRET` = "test-google-client-secret", when the app starts, then the Google client uses exactly those values and asks for exactly the scopes "openid", "email" and "profile". | 002-AC1 (Scope: client settings from environment) |
| `OAuthClientConfigIT#gitHubClientComesFromEnvironmentWithReadUserAndUserEmailScopes` | Given `GITHUB_CLIENT_ID` = "test-github-client-id" and `GITHUB_CLIENT_SECRET` = "test-github-client-secret", when the app starts, then the GitHub client uses exactly those values and asks for exactly the scopes "read:user" and "user:email". | 002-AC1 (Scope: client settings from environment) |

## OAuthLoggingIT (integration, real Postgres, fake OAuth provider, captured log output)

Both tests raise logging to TRACE for our own code and DEBUG for Spring Security, then restore
it afterwards.

| Test | Behaviour | Covers |
|---|---|---|
| `OAuthLoggingIT#googleLoginLogsNoTokensSecretsOrProviderResponse` | Given a Google login, when it completes, then the captured log output mentions the callback path `/login/oauth2/code/google` (so logging was captured) but contains none of: the access token the provider issued, the ID token, a marker value that only appears in the provider's raw user-info response, or the Google client secret. | 002-AC7 |
| `OAuthLoggingIT#gitHubLoginLogsNoTokensSecretsOrProviderResponse` | Given a GitHub login (id 424242), when it completes, then the captured log output mentions `/login/oauth2/code/github` but contains none of: the access token, the marker value from the raw user response, or the GitHub client secret. | 002-AC7 |

## AppUserSchemaIT (integration, real Postgres)

| Test | Behaviour | Covers |
|---|---|---|
| `AppUserSchemaIT#databaseRejectsTwoUsersWithSameProviderAndSubject` | Given a row for provider "github" and subject "schema-sub-<random>", when a second row with the same provider and subject is inserted directly, then the database refuses it. This backs up 002-AC2 even if two logins race. | 002-AC2 |
| `AppUserSchemaIT#timeZoneDefaultsToUtc` | Given a row inserted without a time zone, when it is read back, then its time zone is "UTC". | 002-AC1 (Scope: `app_user` table) |
