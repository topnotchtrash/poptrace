# Spec 003: API tokens (access and refresh), protect `/api/**`

Risk tier: HIGH
Needs: 002
Coverage doc: `test-coverage/auth.md`

## Goal

After OAuth login the backend issues its own tokens, so the web app now and the mobile app
later call the same stateless API.

## Scope

- Access token: signed JWT, 15 minute lifetime, subject = `app_user.id`, signing key from env
  `JWT_SECRET` (at least 32 bytes; startup fails clearly if missing or too short).
- Refresh token: opaque random value (at least 256 bits), 30 day lifetime, stored only as a
  SHA-256 hash in a new `refresh_token` table with `user_id`, `family_id`, `expires_at`,
  `revoked_at`, `created_at`.
- Web delivery: after a successful OAuth login (spec 002) the backend sets the refresh token
  as a cookie (`HttpOnly`, `SameSite=Lax`, path `/api/auth`) and redirects to `APP_BASE_URL`.
  The web client then calls `POST /api/auth/refresh` to get its first access token. The
  cookie's `Secure` flag comes from env `COOKIE_SECURE` (default `true`; local `.env` sets
  `false` for plain-http localhost).
- `POST /api/auth/refresh` returns a new access token as JSON and rotates the refresh token.
- `POST /api/auth/logout` revokes the current refresh token family and clears the cookie. It
  is authenticated by the refresh cookie only, so logout works even after the access token
  has expired.
- `GET /api/me` returns the current user's id, email, display name and time zone.
- `/api/**` (except `/api/auth/refresh` and `/api/auth/logout`) requires a valid access token
  in `Authorization: Bearer`. These paths do not use the server session from spec 002; the
  session exists only for the OAuth handshake.
- Cross-site protection for the two cookie endpoints: a request whose `Origin` header is
  present and not equal to `APP_BASE_URL` gets `403` and changes nothing.
- CORS: `/api/**` allows only the `APP_BASE_URL` origin, with credentials.
- New env vars `JWT_SECRET` and `COOKIE_SECURE` are documented in `.env.example` with empty
  values.

## Acceptance criteria

1. A valid access token reaches `GET /api/me` and gets the caller's own data.
2. Missing, malformed, expired or wrongly signed access tokens get `401`.
3. Refresh with a valid token returns a new access token and a new refresh token; the old
   refresh token stops working.
4. Reusing an already-rotated refresh token revokes the whole family (all its tokens fail
   afterwards).
5. Expired or revoked refresh tokens get `401`.
6. Refresh tokens are never stored in plain text (the table holds hashes only).
7. Logout revokes the family; a later refresh with it fails. Logout succeeds with a valid
   refresh cookie and no access token.
8. The app refuses to start without `JWT_SECRET` or with one shorter than 32 bytes.
9. A token issued for user A never returns user B's data (`/api/me` IT with two users).
10. Refresh or logout with `Origin: https://evil.example` gets `403`; the refresh token stays
    valid and unrotated.
11. A CORS preflight from `APP_BASE_URL` is allowed; one from `https://evil.example` gets no
    `Access-Control-Allow-Origin` header.
12. With `COOKIE_SECURE=true` the refresh cookie has the `Secure` attribute; with `false` it
    does not. `HttpOnly`, `SameSite=Lax` and path `/api/auth` are set in both cases.

## Out of scope

Mobile PKCE flow (with the mobile app), session management UI.
