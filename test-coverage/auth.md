# Auth

Sign-in with Google or GitHub, user records, which paths need authentication, and the
backend's own access and refresh tokens (spec 003).

All tests here except `JwtSecretStartupTest` are integration tests against a real Postgres
container. None of them call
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

## Spec 003: API tokens

How these tests get tokens: each test signs a new fake user in through the real GitHub (or
Google) login above. The login answer sets the refresh-token cookie `poptrace_refresh`. The test
then calls `POST /api/auth/refresh` with that cookie and `Origin: http://app.poptrace.test`, as the
web app would, and gets an access token back as JSON (`accessToken`). Unless a test says
otherwise, refresh and logout calls carry that cookie and that Origin and no `Authorization`
header.

Tests that need a forged or expired access token sign one themselves with the test signing key
(`JWT_SECRET` from the test settings, a fake value) or with a random other key. "The user's
refresh-token rows" means rows in the `refresh_token` table with that user's id.

`COOKIE_SECURE` is not set in the test settings, so its default (`true`) applies everywhere
except `InsecureRefreshCookieIT`.

## AccessTokenIT (integration, real Postgres, fake OAuth provider)

| Test | Behaviour | Covers |
|---|---|---|
| `AccessTokenIT#validAccessTokenReturnsCallersOwnData` | Given a signed-in user with email "token-<github id>@example.test" and name "Token Fake <github id>" and an access token from refresh, when `GET /api/me` is called with `Authorization: Bearer <that token>`, then the answer is 200 JSON with that user's `id`, `email`, `displayName`, and `timeZone` "UTC". | 003-AC1 |
| `AccessTokenIT#accessTokenIsSignedJwtForTheUserLastingFifteenMinutes` | Given an access token from refresh, when it is decoded, then it is a JWT signed with HS256 that verifies against `JWT_SECRET`, its subject is the user's `app_user.id`, and its expiry is exactly 15 minutes after its issue time. | 003-AC1 (Scope: access token format and lifetime) |
| `AccessTokenIT#missingAccessTokenGets401` | Given no `Authorization` header, when `GET /api/me` is called, then the answer is 401 JSON with no redirect. | 003-AC2 |
| `AccessTokenIT#malformedAccessTokenGets401` | Given `Authorization: Bearer not-a-jwt`, when `GET /api/me` is called, then the answer is 401 and the body contains no "exception", "dev.poptrace" or "java.". | 003-AC2 |
| `AccessTokenIT#expiredAccessTokenGets401` | Given a token signed with the right key for a real user, issued 2 hours ago and expired 1 hour ago, when it is used on `GET /api/me`, then the answer is 401. | 003-AC2 |
| `AccessTokenIT#accessTokenSignedWithAnotherKeyGets401` | Given a token for a real user, valid for 10 more minutes, but signed with a random 32-byte key that is not `JWT_SECRET`, when it is used on `GET /api/me`, then the answer is 401. | 003-AC2 |
| `AccessTokenIT#unsignedAccessTokenGets401` | Given an unsigned token (algorithm "none") for a real user, valid for 10 more minutes, when it is used on `GET /api/me`, then the answer is 401. | 003-AC2 |
| `AccessTokenIT#accessTokenForUnknownUserGets401` | Given a correctly signed, unexpired token whose subject is a random id that belongs to no user, when it is used on `GET /api/me`, then the answer is 401. | 003-AC2 (edge: valid signature, no such user) |
| `AccessTokenIT#refreshCookieDoesNotAuthenticateApiRequests` | Given a signed-in user's valid refresh cookie and no `Authorization` header, when `GET /api/me` is called with only that cookie, then the answer is 401. | 003-AC2 (Scope: `/api/**` needs a bearer token) |
| `AccessTokenIT#loginSessionDoesNotAuthenticateApiRequests` | Given a browser session that a GitHub login just signed in, when `GET /api/me` is called with that session and no `Authorization` header, then the answer is 401. | 003-AC2 (Scope: `/api/**` does not use the login session) |
| `AccessTokenIT#tokenForUserANeverReturnsUserBsData` | Given two signed-in users A and B, each with their own access token, when A's token is used on `GET /api/me`, then the answer has A's id, email and name; and when B's token is used, the answer has B's id, email and name. | 003-AC9 |

## RefreshTokenIT (integration, real Postgres, fake OAuth provider)

| Test | Behaviour | Covers |
|---|---|---|
| `RefreshTokenIT#refreshReturnsNewAccessTokenAndRotatesRefreshToken` | Given a signed-in user with refresh token R1, when refresh is called with R1, then the answer is 200 with an `accessToken` and a new refresh cookie R2 different from R1; the access token works on `GET /api/me` and returns that user; and refresh with R2 also succeeds. | 003-AC3 |
| `RefreshTokenIT#oldRefreshTokenStopsWorkingAfterRotation` | Given R1 has been used once to refresh, when refresh is called with R1 again, then the answer is 401. | 003-AC3 |
| `RefreshTokenIT#reusingRotatedRefreshTokenRevokesTheWholeFamily` | Given a login token R1 refreshed into R2 and R2 refreshed into R3, when R1 is presented again, then the answer is 401; afterwards refresh with R3 is 401, with R2 is 401, and none of the user's refresh-token rows is left unrevoked. | 003-AC4 |
| `RefreshTokenIT#reuseInOneFamilyLeavesTheUsersOtherFamiliesWorking` | Given the same user signed in twice (two devices, so two families), when the first device's token is rotated and then reused (401), then the second device's refresh token still refreshes with 200. | 003-AC4 (a family is one login, not the whole user) |
| `RefreshTokenIT#expiredRefreshTokenGets401` | Given a signed-in user whose refresh-token row has `expires_at` set to one minute ago, when refresh is called with that token, then the answer is 401. | 003-AC5 |
| `RefreshTokenIT#revokedRefreshTokenGets401` | Given a signed-in user whose refresh-token row has `revoked_at` set to now, when refresh is called with that token, then the answer is 401. | 003-AC5 |
| `RefreshTokenIT#refreshWithoutCookieGets401` | Given no refresh cookie, when refresh is called, then the answer is 401. | 003-AC5 (edge: no token at all) |
| `RefreshTokenIT#unknownRefreshTokenGets401` | Given a well-formed refresh token that was never issued (32 zero bytes, base64url), when refresh is called with it, then the answer is 401. | 003-AC5 (edge: never-issued token) |
| `RefreshTokenIT#refreshTokensAreStoredOnlyAsSha256Hashes` | Given a login token R1 refreshed into R2, when the user's refresh-token rows are read, then there are exactly 2 rows, no column of either row contains R1 or R2 as text, and their `token_hash` values are exactly the SHA-256 hashes of R1 and of R2. | 003-AC6 |
| `RefreshTokenIT#refreshTokenHasAtLeast256BitsAndLastsThirtyDays` | Given a fresh login, when its refresh cookie value is decoded from base64url, then it is at least 32 bytes (256 bits); and its row's `expires_at` is exactly 30 days after its `created_at`. | 003-AC3 (Scope: refresh token size and lifetime) |
| `RefreshTokenIT#refreshIgnoresAnExpiredAccessTokenHeader` | Given a valid refresh cookie and also `Authorization: Bearer <access token that expired 1 hour ago>`, when refresh is called, then the answer is 200 with a new access token. A client holding a stale access token can still refresh. | 003-AC3 (Scope: refresh is authenticated by the cookie only) |

## LogoutIT (integration, real Postgres, fake OAuth provider)

| Test | Behaviour | Covers |
|---|---|---|
| `LogoutIT#logoutRevokesTheWholeFamilyAndClearsTheCookie` | Given a login token R1 refreshed into R2, when logout is called with R2 and no `Authorization` header, then the answer is a success (2xx) whose `Set-Cookie` empties `poptrace_refresh` with `Max-Age=0` and path `/api/auth`; afterwards refresh with R2 is 401, with R1 is 401, and none of the user's refresh-token rows is left unrevoked. | 003-AC7 |
| `LogoutIT#logoutWorksWithAnExpiredAccessTokenHeader` | Given a valid refresh cookie and `Authorization: Bearer <access token that expired 1 hour ago>`, when logout is called, then the answer is a success (2xx) and refresh with that refresh token afterwards is 401. | 003-AC7 |
| `LogoutIT#logoutLeavesTheUsersOtherFamiliesWorking` | Given the same user signed in on two devices, when the first device logs out (2xx), then the first device's refresh token gets 401 and the second device's still refreshes with 200. Logout ends one family, not every login. | 003-AC7 |

## CrossSiteIT (integration, real Postgres, fake OAuth provider)

| Test | Behaviour | Covers |
|---|---|---|
| `CrossSiteIT#refreshFromForeignOriginIsForbiddenAndChangesNothing` | Given a signed-in user's valid refresh cookie, when refresh is called with `Origin: https://evil.example`, then the answer is 403 with no refresh cookie set and no access token in the body; the user's refresh-token rows are exactly as before (same family, hash, expiry, revocation and creation time); and a normal refresh with the same token afterwards succeeds with 200. | 003-AC10 |
| `CrossSiteIT#logoutFromForeignOriginIsForbiddenAndChangesNothing` | Given a signed-in user's valid refresh cookie, when logout is called with `Origin: https://evil.example`, then the answer is 403 with no cookie change; the user's refresh-token rows are exactly as before; and a normal refresh with the same token afterwards succeeds with 200. | 003-AC10 |
| `CrossSiteIT#refreshWithoutOriginHeaderIsAllowed` | Given a valid refresh cookie and no `Origin` header at all, when refresh is called, then the answer is 200. Only a present, different Origin is refused. | 003-AC10 (Scope: "Origin header is present") |
| `CrossSiteIT#corsPreflightFromAppIsAllowedWithCredentials` | Given `Origin: http://app.poptrace.test`, when a CORS preflight (`OPTIONS`, asking for headers "authorization,content-type") is sent for each of `GET /api/me`, `POST /api/auth/refresh` and `POST /api/auth/logout`, then each answer has `Access-Control-Allow-Origin: http://app.poptrace.test` and `Access-Control-Allow-Credentials: true`. | 003-AC11 |
| `CrossSiteIT#corsPreflightFromForeignOriginGetsNoAllowOrigin` | Given `Origin: https://evil.example`, when the same three preflights are sent, then no answer has an `Access-Control-Allow-Origin` header. | 003-AC11 |

## RefreshCookieIT (integration, real Postgres, fake OAuth provider, `COOKIE_SECURE` default)

| Test | Behaviour | Covers |
|---|---|---|
| `RefreshCookieIT#gitHubLoginSetsSecureRefreshCookieAndRedirectsToApp` | Given `COOKIE_SECURE` is not set, when a GitHub login completes, then the browser is sent to `http://app.poptrace.test` and the answer sets a non-empty `poptrace_refresh` cookie with `HttpOnly`, `Secure`, `SameSite=Lax` and path `/api/auth`. | 003-AC12 (Scope: web delivery after login) |
| `RefreshCookieIT#googleLoginSetsSecureRefreshCookieAndRedirectsToApp` | Given `COOKIE_SECURE` is not set, when a Google login completes, then the browser is sent to `http://app.poptrace.test` and the answer sets the same cookie with `HttpOnly`, `Secure`, `SameSite=Lax` and path `/api/auth`. | 003-AC12 (Scope: web delivery after login) |
| `RefreshCookieIT#rotatedRefreshCookieIsAlsoSecure` | Given `COOKIE_SECURE` is not set, when refresh succeeds, then the new `poptrace_refresh` cookie also has `HttpOnly`, `Secure`, `SameSite=Lax` and path `/api/auth`. | 003-AC12 |

## InsecureRefreshCookieIT (integration, real Postgres, fake OAuth provider, `COOKIE_SECURE=false`)

| Test | Behaviour | Covers |
|---|---|---|
| `InsecureRefreshCookieIT#loginSetsRefreshCookieWithoutSecureWhenCookieSecureIsFalse` | Given `COOKIE_SECURE=false`, when a GitHub login completes, then the browser is sent to `http://app.poptrace.test` and the `poptrace_refresh` cookie has `HttpOnly`, `SameSite=Lax` and path `/api/auth` but no `Secure`. | 003-AC12 |
| `InsecureRefreshCookieIT#rotatedRefreshCookieIsAlsoWithoutSecure` | Given `COOKIE_SECURE=false`, when refresh succeeds, then the new cookie has `HttpOnly`, `SameSite=Lax` and path `/api/auth` but no `Secure`. | 003-AC12 |

## JwtSecretStartupTest (unit, no database)

Each test starts only the access-token configuration, reading the real `application.yml` and
not the test settings file, so `JWT_SECRET` is absent unless the test sets it.

| Test | Behaviour | Covers |
|---|---|---|
| `JwtSecretStartupTest#missingJwtSecretStopsStartup` | Given no `JWT_SECRET`, when the configuration starts, then startup fails with a message naming `JWT_SECRET`. | 003-AC8 |
| `JwtSecretStartupTest#emptyJwtSecretStopsStartup` | Given `JWT_SECRET` set to an empty value, when the configuration starts, then startup fails with a message naming `JWT_SECRET`. | 003-AC8 |
| `JwtSecretStartupTest#jwtSecretOf31BytesStopsStartupWithoutPrintingIt` | Given `JWT_SECRET` = 31 letters "k" (31 bytes), when the configuration starts, then startup fails with a message naming `JWT_SECRET` and "32 bytes", and the message does not contain the secret itself. | 003-AC8 |
| `JwtSecretStartupTest#jwtSecretOf32BytesStarts` | Given `JWT_SECRET` = 32 letters "k" (32 bytes), when the configuration starts, then it starts without error. | 003-AC8 |
