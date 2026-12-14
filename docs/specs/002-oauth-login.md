# Spec 002: OAuth login (Google, GitHub) and user records

Risk tier: HIGH
Needs: 001
Coverage doc: `test-coverage/auth.md`

## Goal

A person can sign in with Google or GitHub. The first sign-in creates a PopTrace user; later
sign-ins find the same user. No passwords are stored.

## Scope

- Spring Security OAuth2 login for `google` and `github`, client ids and secrets from
  environment variables (`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GITHUB_CLIENT_ID`,
  `GITHUB_CLIENT_SECRET`). Scopes: Google `openid email profile`; GitHub `read:user user:email`.
- Flyway migration creating `app_user`:
  `id uuid pk, provider text not null, provider_subject text not null, email text,
  display_name text, time_zone text not null default 'UTC', created_at timestamptz not null,
  last_login_at timestamptz not null, unique (provider, provider_subject)`.
- A user is identified by `(provider, provider_subject)`, never by email (emails change and
  can collide across providers). The subject is Google's `sub` claim and GitHub's numeric user
  `id` (stored as text).
- After successful login the backend redirects to `APP_BASE_URL` (env var, default
  `http://localhost:5173`, documented in `.env.example`). Token issuance is spec 003; here a
  server session is enough.
- Public paths (no authentication): `GET /actuator/health`, the OAuth start and callback paths
  (`/oauth2/authorization/**`, `/login/oauth2/code/**`) and `/error`. Everything else requires
  authentication.

## Acceptance criteria

1. First successful login with a provider creates exactly one `app_user` row with provider,
   subject, email and display name from the provider.
2. A second login with the same provider and subject creates no new row and updates
   `last_login_at`, `email` and `display_name`.
3. The same email arriving from Google and from GitHub produces two separate users.
4. A login where the provider returns no subject is rejected and creates no row.
5. The public paths listed in Scope are reachable without authentication (health returns
   `200`; `/oauth2/authorization/github` redirects to the provider); every other path requires
   authentication.
6. Unauthenticated requests to `/api/**` get `401` with a JSON body, never a redirect to a
   login page and never a stack trace.
7. Nothing logs tokens, client secrets or full provider responses.
8. Tests use a mocked OAuth provider (no real Google or GitHub calls, no real secrets in CI).

## Out of scope

Access and refresh tokens (003), logout UI, account linking between providers, frontend.
