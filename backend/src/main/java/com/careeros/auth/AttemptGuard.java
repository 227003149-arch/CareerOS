package com.careeros.auth;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Single-process, bounded reservations. Never retain addresses, codes or passwords. */
final class AttemptGuard {
    private record Window(Instant end,int count) {}
    private final Clock clock;
    private final Map<String,Window> windows=new HashMap<>();

    AttemptGuard(Clock clock) { this.clock=clock; }

    synchronized void reserve(String key,int limit) {
        Instant now=clock.instant();
        var bucket=windows.get(key);
        if (bucket==null || !now.isBefore(bucket.end())) {
            if (windows.size()>=10000) windows.values().removeIf(w->!now.isBefore(w.end()));
            if (windows.size()>=10000) throw limited();
            bucket=new Window(now.plusSeconds(60),0);
        }
        if (bucket.count()>=limit) throw limited();
        windows.put(key,new Window(bucket.end(),bucket.count()+1));
    }

    synchronized void clear(String key) { windows.remove(key); }

    private ResponseStatusException limited() {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts. Wait one minute and try again.");
    }
}
