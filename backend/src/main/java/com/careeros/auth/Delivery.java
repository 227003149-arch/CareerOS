package com.careeros.auth;

import java.io.IOException;
import java.nio.file.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Component
class Delivery {
    private final String directory;

    Delivery(@Value("${careeros.outbox:}") String directory) { this.directory = directory; }

    boolean local() { return !directory.isBlank(); }

    void requireConfigured() {
        if (!local()) throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Email delivery is unconfigured.");
    }

    void deliver(String purpose, String address, String code) {
        requireConfigured();
        try {
            Path folder = Files.createDirectories(Path.of(directory));
            if (Files.isSymbolicLink(folder)) throw new IOException();
            try (var files = Files.newDirectoryStream(folder, "*.code")) {
                for (Path path : files) {
                    if (Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS).toMillis() < System.currentTimeMillis()-1200000)
                        Files.deleteIfExists(path);
                }
            }
            Path target=folder.resolve(purpose+"-"+Codes.digest(address)+".code");
            Files.writeString(target,code,LinkOption.NOFOLLOW_LINKS,StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Local delivery unavailable.");
        }
    }
}
