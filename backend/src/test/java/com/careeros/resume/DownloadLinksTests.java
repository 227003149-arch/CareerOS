package com.careeros.resume;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DownloadLinksTests {
    @Test void expiryUsesServerClockAndBindsBothOwnerAndVersion() {
        var clock = mock(Clock.class);
        var now = Instant.parse("2026-01-01T00:00:00Z");
        when(clock.instant()).thenReturn(now);
        var links = new DownloadLinks(clock);
        var owner = UUID.randomUUID();
        var version = UUID.randomUUID();
        var link = links.issue(owner,version);
        var signature = link.url().split("signature=")[1];
        assertThat(link.expires()).isEqualTo(now.plusSeconds(120).getEpochSecond());
        links.check(owner,version,link.expires(),signature);
        assertThatThrownBy(() -> links.check(UUID.randomUUID(),version,link.expires(),signature))
            .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> links.check(owner,UUID.randomUUID(),link.expires(),signature))
            .isInstanceOf(ResponseStatusException.class);
        when(clock.instant()).thenReturn(now.plusSeconds(120));
        assertThatThrownBy(() -> links.check(owner,version,link.expires(),signature))
            .isInstanceOf(ResponseStatusException.class);
    }
}
