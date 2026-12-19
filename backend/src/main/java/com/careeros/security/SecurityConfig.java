package com.careeros.security;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return new Pbkdf2PasswordEncoder("",16,600000,Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, AccessTokens decoder,
            @Value("${careeros.secure:true}") boolean secure,
            @Value("${springdoc.api-docs.enabled:false}") boolean docsEnabled) throws Exception {
        var csrf = new CookieCsrfTokenRepository();
        csrf.setCookieCustomizer(c -> c.httpOnly(true).sameSite("Strict").secure(secure).path("/"));
        return http
            .csrf(c -> c.csrfTokenRepository(csrf))
            .oauth2ResourceServer(o -> o.jwt(j -> j.decoder(decoder).jwtAuthenticationConverter(jwt ->
                new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_"+jwt.getClaimAsString("role")))))))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c -> c.disable())
            .logout(l -> l.disable())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.GET, "/actuator/health","/api/v1/auth/csrf").permitAll();
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/register","/api/v1/auth/login",
                    "/api/v1/auth/refresh","/api/v1/auth/logout","/api/v1/auth/verify",
                    "/api/v1/auth/resend","/api/v1/auth/forgot","/api/v1/auth/reset",
                    "/api/v1/auth/confirm-email").permitAll();
                auth.requestMatchers(HttpMethod.GET,"/api/v1/public/profiles/*").permitAll();
                auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
                auth.requestMatchers("/api/v1/me","/api/v1/me/**",
                    "/api/v1/applications/**", "/api/v1/interviews/**", "/api/v1/skills/**",
                    "/api/v1/goals/**", "/api/v1/resumes/**", "/api/v1/dashboard",
                    "/api/v1/jobs/**", "/api/v1/community/**", "/api/v1/notifications/**", "/api/v1/ai/**").hasAnyRole("USER","ADMIN");
                if (docsEnabled) {
                    auth.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                }
                auth.anyRequest().denyAll();
            }).build();
    }
}
