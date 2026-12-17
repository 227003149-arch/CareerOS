package com.careeros.auth;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

class DeliveryTests {
    @Test void noProviderFailsClosed() {
        var delivery = new Delivery("");
        assertThat(delivery.local()).isFalse();
        assertThatThrownBy(delivery::requireConfigured).isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("503");
    }
}
