package com.careeros.auth;

import java.time.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttemptGuardTests {
    @Test void windowsExpireIndependentlyAndSuccessfulVerificationClearsTheCounter() {
        Clock clock=mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.EPOCH);
        var guard=new AttemptGuard(clock);
        guard.reserve("a",1);
        guard.reserve("b",1);
        assertThatThrownBy(()->guard.reserve("a",1)).isInstanceOf(ResponseStatusException.class);
        guard.clear("a");
        guard.reserve("a",1);
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(60));
        guard.reserve("b",1);
        guard.reserve("a",1);
    }

    @Test void simultaneousRequestsShareOneBudget() throws Exception {
        var guard=new AttemptGuard(Clock.fixed(Instant.EPOCH,ZoneOffset.UTC));
        try(var pool=Executors.newFixedThreadPool(6)) {
            Callable<Boolean> attempt=()->{
                try { guard.reserve("account",5); return true; }
                catch(ResponseStatusException e) { assertThat(e.getStatusCode().value()).isEqualTo(429); return false; }
            };
            int admitted=0;
            for(var task:pool.invokeAll(java.util.Collections.nCopies(15,attempt))) if(task.get()) admitted++;
            assertThat(admitted).isEqualTo(5);
        }
    }
}
