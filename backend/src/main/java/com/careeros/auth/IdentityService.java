package com.careeros.auth;

import com.careeros.security.AccessTokens;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
public class IdentityService {
    private final IdentityStore store;
    private final PasswordEncoder passwords;
    private final Delivery delivery;
    private final AccessTokens access;
    private final ApplicationEventPublisher events;
    private final String dummy;
    private final AttemptGuard attempts=new AttemptGuard(java.time.Clock.systemUTC());

    IdentityService(IdentityStore store, PasswordEncoder passwords, Delivery delivery, AccessTokens access,
                    ApplicationEventPublisher events) {
        this.events=events;
        this.store=store;
        this.passwords=passwords;
        this.delivery=delivery;
        this.access=access;
        dummy=passwords.encode(Codes.generate());
    }

    static ResponseStatusException invalid() {
        return new ResponseStatusException(BAD_REQUEST,"Invalid or expired code.");
    }

    private static ResponseStatusException denied() {
        return new ResponseStatusException(UNAUTHORIZED,"Check your credentials and verify your email.");
    }

    private String normalize(String email) { return email.toLowerCase(Locale.ROOT); }

    public void register(String email, String password, String name) {
        delivery.requireConfigured();
        String address=normalize(email);
        attempts.reserve("verify:"+Codes.digest(address),3);
        store.register(address,passwords.encode(password),name.strip())
            .ifPresent(id -> send(id,"verify",address));
    }

    private void send(UUID id, String purpose, String address) {
        String code=Codes.generate();
        store.issue(id,purpose,Codes.digest(code),address);
        delivery.deliver(purpose,address,code);
    }

    public void request(String email, String purpose) {
        delivery.requireConfigured();
        attempts.reserve(purpose+":"+Codes.digest(normalize(email)),3);
        String expected=purpose.equals("verify") ? "PENDING" : "ACTIVE";
        store.byEmail(normalize(email)).flatMap(a -> store.lock(a.id()))
            .filter(a -> a.status().equals(expected) && a.email().equals(normalize(email)))
            .ifPresent(a -> send(a.id(),purpose,a.email()));
    }

    public void redeem(String purpose, String code, String password) {
        String digest=Codes.digest(code);
        var account=store.actionOwner(digest,purpose).flatMap(store::lock).orElseThrow(IdentityService::invalid);
        var action=store.consume(digest);
        if (purpose.equals("verify") && account.status().equals("PENDING")) {
            store.activate(account.id());
            events.publishEvent(new AccountEvent(account.id(),"Email verified."));
        } else if (purpose.equals("reset") && account.status().equals("ACTIVE")) {
            store.password(account.id(),passwords.encode(password));
            events.publishEvent(new AccountEvent(account.id(),"Password reset. All sessions ended."));
        } else if (purpose.equals("email") && account.status().equals("ACTIVE")) {
            store.email(account.id(),action.newEmail());
            events.publishEvent(new AccountEvent(account.id(),"Email address changed. All sessions ended."));
        } else throw invalid();
    }

    record Tokens(String access, String refresh) {}

    private Tokens tokens(IdentityStore.Account account, UUID session) {
        String raw=Codes.generate();
        store.addRefresh(Codes.digest(raw),session);
        return new Tokens(access.issue(account.id(),session,account.role()),raw);
    }

    public Tokens login(String email, String password) {
        String key="login:"+Codes.digest(normalize(email));
        attempts.reserve(key,5);
        var candidate=store.byEmail(normalize(email));
        if (!passwords.matches(password,candidate.map(IdentityStore.Account::passwordHash).orElse(dummy)))
            throw denied();
        var account=candidate.flatMap(a -> store.lock(a.id()).filter(a::equals))
            .filter(a -> a.status().equals("ACTIVE")).orElseThrow(IdentityService::denied);
        attempts.clear(key);
        return tokens(account,store.start(account.id()));
    }

    public Optional<Tokens> refresh(String raw) {
        String digest=Codes.digest(raw);
        var session=store.session(digest);
        if (session.isEmpty()) return Optional.empty();
        var s=session.get();
        var account=store.lock(s.userId());
        if (account.isEmpty() || !account.get().status().equals("ACTIVE") || !store.rotate(digest)) {
            // Commit revocation even when the controller subsequently returns 401.
            store.end(s.id());
            return Optional.empty();
        }
        return Optional.of(tokens(account.get(),s.id()));
    }

    public void logout(String raw) {
        store.session(Codes.digest(raw)).ifPresent(s -> store.end(s.id()));
    }

    private void confirm(UUID id, String password) {
        String key="confirm:"+id;
        attempts.reserve(key,5);
        var account=store.lock(id).filter(a->a.status().equals("ACTIVE")).orElseThrow(IdentityService::denied);
        if (!passwords.matches(password,account.passwordHash()))
            throw new ResponseStatusException(FORBIDDEN,"Current password is incorrect.");
        attempts.clear(key);
    }

    public void changeEmail(UUID id, String current, String email) {
        delivery.requireConfigured();
        confirm(id,current);
        attempts.reserve("email:"+id,3);
        if (store.byEmail(normalize(email)).isEmpty()) send(id,"email",normalize(email));
    }

    public void changePassword(UUID id, String current, String password) {
        confirm(id,current);
        store.password(id,passwords.encode(password));
        events.publishEvent(new AccountEvent(id,"Password changed. All sessions ended."));
    }

    public void delete(UUID id, String current) {
        confirm(id,current);
        store.delete(id);
    }
}
