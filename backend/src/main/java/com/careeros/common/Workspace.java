package com.careeros.common;

import java.net.URI;
import java.security.Principal;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

public final class Workspace {
    private static final java.util.Set<String> ZONES = ZoneId.getAvailableZoneIds();
    private Workspace() {}

    public static UUID owner(Principal principal) {
        return UUID.fromString(principal.getName());
    }

    public static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "Resource not found.");
    }

    public static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(BAD_REQUEST, message);
    }

    public static void https(String value) {
        if (value == null) return;
        try {
            URI uri = URI.create(value);
            if (uri.getHost() != null && "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null) return;
        } catch (IllegalArgumentException ignored) {
            // Never echo user-provided links in errors.
        }
        throw invalid("Use a valid HTTPS URL without credentials.");
    }

    public static ZoneId zone(String value) {
        if (!ZONES.contains(value)) throw invalid("Choose an IANA time zone such as Asia/Kolkata.");
        return ZoneId.of(value);
    }
}
