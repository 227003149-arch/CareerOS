package com.careeros.resume;

import com.careeros.common.Workspace;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.*;
import org.springframework.stereotype.Component;

@Component
class DownloadLinks {
    private final SecretKey key;
    private final Clock clock;

    DownloadLinks() { this(Clock.systemUTC()); }

    DownloadLinks(Clock clock) {
        this.clock = clock;
        try {
            var generator = KeyGenerator.getInstance("HmacSHA256");
            generator.init(256);
            key = generator.generateKey();
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    record Link(String url, long expires) {}

    Link issue(UUID user, UUID id) {
        long expires = clock.instant().getEpochSecond()+120;
        return new Link("/api/v1/resumes/"+id+"/download?expires="+expires+"&signature="+sign(user,id,expires),expires);
    }

    void check(UUID user, UUID id, long expires, String signature) {
        if (expires<=clock.instant().getEpochSecond() || !MessageDigest.isEqual(
            sign(user,id,expires).getBytes(StandardCharsets.US_ASCII),signature.getBytes(StandardCharsets.US_ASCII)))
            throw Workspace.missing();
    }

    private String sign(UUID user, UUID id, long expires) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            var data = (user+":"+id+":"+expires).getBytes(StandardCharsets.US_ASCII);
            return HexFormat.of().formatHex(mac.doFinal(data));
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
}
