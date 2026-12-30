package dev.poptrace.auth;

import java.util.UUID;

/** What a user may see about themselves via GET /api/me. */
record UserProfile(UUID id, String email, String displayName, String timeZone) {}
