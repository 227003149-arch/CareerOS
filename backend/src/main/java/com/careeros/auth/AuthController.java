package com.careeros.auth;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final IdentityService service;
    private final Delivery delivery;
    private final boolean secure;

    AuthController(IdentityService service, Delivery delivery, @Value("${careeros.secure:true}") boolean secure) {
        this.service=service;
        this.delivery=delivery;
        this.secure=secure;
    }

    record Registration(@NotBlank @Size(max=100) String fullName,
        @NotBlank @Email @Size(max=254) String email, @NotBlank @Size(min=12,max=128) String password) {}
    record Login(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(max=128) String password) {}
    record Address(@NotBlank @Email @Size(max=254) String email) {}
    record Code(@NotBlank @Size(max=100) String code) {}
    record Reset(@NotBlank @Size(max=100) String code,@NotBlank @Size(min=12,max=128) String password) {}
    record Change(@NotBlank @Size(max=128) String current,@NotBlank @Size(min=12,max=128) String password) {}
    record Removal(@NotBlank @Size(max=128) String current) {}

    @GetMapping("/auth/csrf")
    Map<String,Object> csrf(CsrfToken token) {
        return Map.of("token",token.getToken(),"localDelivery",delivery.local());
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void register(@Valid @RequestBody Registration body) {
        service.register(body.email(),body.password(),body.fullName());
    }

    @PostMapping("/auth/resend")
    void resend(@Valid @RequestBody Address body) { service.request(body.email(),"verify"); }

    @PostMapping("/auth/forgot")
    void forgot(@Valid @RequestBody Address body) { service.request(body.email(),"reset"); }

    @PostMapping("/auth/verify")
    void verify(@Valid @RequestBody Code body) { service.redeem("verify",body.code(),null); }

    @PostMapping("/auth/confirm-email")
    void confirm(@Valid @RequestBody Code body) { service.redeem("email",body.code(),null); }

    @PostMapping("/auth/reset")
    void reset(@Valid @RequestBody Reset body) { service.redeem("reset",body.code(),body.password()); }

    private void cookie(HttpServletResponse response, String value) {
        response.addHeader(HttpHeaders.SET_COOKIE,ResponseCookie.from("careeros_refresh",value)
            .httpOnly(true).secure(secure).sameSite("Strict").path("/api/v1/auth")
            .maxAge(value.isEmpty()?Duration.ZERO:Duration.ofDays(7)).build().toString());
    }

    private Map<String,String> session(HttpServletResponse response, IdentityService.Tokens tokens) {
        cookie(response,tokens.refresh());
        return Map.of("accessToken",tokens.access());
    }

    @PostMapping("/auth/login")
    Map<String,String> login(@Valid @RequestBody Login body, HttpServletResponse response,
                             @CookieValue(name="careeros_refresh",defaultValue="") String previous) {
        var tokens=service.login(body.email(),body.password());
        if (!previous.isEmpty()) service.logout(previous);
        return session(response,tokens);
    }

    @PostMapping("/auth/refresh")
    Map<String,String> refresh(@CookieValue(name="careeros_refresh",defaultValue="") String raw,
                               HttpServletResponse response) {
        var tokens=service.refresh(raw).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Session expired."));
        return session(response,tokens);
    }

    @PostMapping("/auth/logout")
    void logout(@CookieValue(name="careeros_refresh",defaultValue="") String raw, HttpServletResponse response) {
        service.logout(raw);
        cookie(response,"");
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
    @PostMapping("/me/email")
    void email(@AuthenticationPrincipal Jwt user,@Valid @RequestBody Login body) {
        service.changeEmail(UUID.fromString(user.getSubject()),body.password(),body.email());
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
    @PostMapping("/me/password")
    void password(@AuthenticationPrincipal Jwt user,@Valid @RequestBody Change body,HttpServletResponse response) {
        service.changePassword(UUID.fromString(user.getSubject()),body.current(),body.password());
        cookie(response,"");
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
    @DeleteMapping("/me")
    void delete(@AuthenticationPrincipal Jwt user,@Valid @RequestBody Removal body,HttpServletResponse response) {
        service.delete(UUID.fromString(user.getSubject()),body.current());
        cookie(response,"");
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
    @GetMapping("/admin/access")
    Map<String,String> admin() { return Map.of("role","ADMIN"); }
}
