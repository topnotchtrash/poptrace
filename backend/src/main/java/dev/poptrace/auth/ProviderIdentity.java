package dev.poptrace.auth;

/** Who the OAuth provider says signed in. The subject is unique only within its provider. */
record ProviderIdentity(String provider, String subject, String email, String displayName) {}
