package dev.poptrace.auth;

import java.util.UUID;

/** A principal from a completed OAuth login, whichever provider it came from. */
interface PopTraceUser {

    UUID userId();
}
