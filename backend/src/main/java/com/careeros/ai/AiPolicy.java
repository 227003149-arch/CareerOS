package com.careeros.ai;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
class AiPolicy {
    record Settings(boolean localConsent, boolean vectorAvailable, boolean generationAvailable,
                    int requestsToday, int dailyLimit, int reservedTokens, int tokenLimit, int perMinute) {}

    private final AiRepository store;
    private final int daily, tokens, minute;
    private final boolean vector;
    private final ModelProvider models;

    AiPolicy(AiRepository store, ModelProvider models, @Value("${careeros.ai.daily-limit:20}") int daily,
             @Value("${careeros.ai.daily-tokens:65536}") int tokens,
             @Value("${careeros.ai.per-minute:5}") int minute,
             @Value("${careeros.ai.vector:false}") boolean vector) {
        this.store=store;
        this.models=models;
        this.daily=daily;
        this.tokens=tokens;
        this.minute=minute;
        this.vector=vector;
        if (daily<1 || tokens<1 || minute<1) throw new IllegalArgumentException("AI limits must be positive.");
    }

    @Transactional(readOnly=true)
    Settings settings(UUID user) {
        var used=store.totals(user);
        return new Settings(store.grant(user).isPresent(),vector,models.canGenerate(),used.today(),daily,used.tokens(),tokens,minute);
    }

    Settings consent(UUID user, boolean allow) {
        store.lock(user);
        store.consent(user,allow);
        return settings(user);
    }

    @Transactional(readOnly=true)
    UUID grant(UUID user) {
        return store.grant(user).orElseThrow(AiPolicy::denied);
    }

    static ResponseStatusException denied() {
        return new ResponseStatusException(FORBIDDEN,"Allow local processing in Settings before continuing.");
    }

    // Serialize admissions, never hold the user lock across model execution.
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    UUID reserve(UUID user, UUID grant, String operation, int requested) {
        store.lock(user);
        if (!grant(user).equals(grant)) throw denied();
        var used=store.totals(user);
        if (used.today()>=daily || requested>tokens-used.tokens())
            throw new ResponseStatusException(TOO_MANY_REQUESTS,"Daily AI limit reached. Allowance resets at 00:00 UTC.");
        if (used.minute()>=minute)
            throw new ResponseStatusException(TOO_MANY_REQUESTS,"AI request limit reached. Wait one minute and try again.");
        return store.reserve(user,operation,requested);
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    void finish(UUID user, UUID attempt, String outcome) { store.finish(user,attempt,outcome); }
}
