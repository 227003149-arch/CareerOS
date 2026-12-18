package com.careeros.resume;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Component
@EnableScheduling
public class PrivateFiles {
    private final Path directory;
    private final JdbcClient db;

    PrivateFiles(@Value("${careeros.resume-directory:}") String root, JdbcClient db) {
        directory = root.isBlank() ? null : Path.of(root).toAbsolutePath().normalize();
        this.db = db;
    }

    private Path path(UUID id) {
        if (directory==null) throw unavailable();
        return directory.resolve(id+".pdf");
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(SERVICE_UNAVAILABLE,"Private document storage is unavailable.");
    }

    void write(UUID id, byte[] data) {
        var file = path(id);
        try {
            Files.createDirectories(directory);
            try (var output = Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCompletion(int status) {
                        if (status==STATUS_ROLLED_BACK) remove(file);
                    }
                });
                output.write(data);
            }
        } catch (IOException e) { throw unavailable(); }
    }

    byte[] read(UUID id) {
        try (var stream = Files.newInputStream(path(id),LinkOption.NOFOLLOW_LINKS)) {
            return stream.readNBytes(ResumeService.MAX_BYTES+1);
        } catch (IOException e) { throw unavailable(); }
    }

    private boolean remove(Path file) {
        try {
            Files.deleteIfExists(file);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // Runs after a committed deletion or on a later tick following a crash.
    @Scheduled(fixedDelay=60000)
    public synchronized void cleanUp() {
        if (directory==null) return;
        var ids = db.sql("select object_id from pending_file_deletions order by queued_at limit 100")
            .query(UUID.class).list();
        for (UUID id : ids) {
            if (remove(path(id))) db.sql("delete from pending_file_deletions where object_id=?").param(id).update();
        }
    }
}
