package dev.poptrace.auth;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;

/** Minimal JSON error bodies for the security layer. Codes are fixed strings, never input. */
final class JsonErrors {

    private JsonErrors() {}

    static void write(HttpServletResponse response, int status, String errorCode) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + errorCode + "\"}");
    }
}
