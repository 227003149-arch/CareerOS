package com.careeros.security;

import com.careeros.auth.IdentityStore;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

@Component
public class AccessTokens implements JwtDecoder {
    private final NimbusJwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public AccessTokens(IdentityStore store) {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        var key = new SecretKeySpec(secret,"HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator("careeros"),
            jwt -> {
                if (jwt.getExpiresAt()!=null && jwt.getAudience().contains("careeros-api")
                        && store.live(UUID.fromString(jwt.getClaimAsString("sid")),
                            UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("role")))
                    return OAuth2TokenValidatorResult.success();
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
            }));
    }

    public String issue(UUID id, UUID session, String role) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("careeros").subject(id.toString())
            .audience(List.of("careeros-api")).issuedAt(now).expiresAt(now.plusSeconds(600))
            .claim("sid",session.toString()).claim("role",role).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    }

    @Override public Jwt decode(String token) { return decoder.decode(token); }
}
