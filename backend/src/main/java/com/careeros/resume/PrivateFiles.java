package com.careeros.resume;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.transaction.*;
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

    private final SupabaseObjects cloud;
    private final TransactionTemplate separate;

    PrivateFiles(@Value("${careeros.resume-directory:}") String root, JdbcClient db,
                 Optional<SupabaseObjects> storage,PlatformTransactionManager transactions) {
        cloud=storage.orElse(null);
        if (cloud!=null && !root.isBlank()) throw new IllegalStateException("Conflicting private storage settings.");
        separate=new TransactionTemplate(transactions);
        separate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        directory = root.isBlank() ? null : Path.of(root).toAbsolutePath().normalize();
        this.db = db;
    }

    boolean remote() { return cloud!=null; }

    private Path path(UUID id) {
        if (directory==null) throw unavailable();
        return directory.resolve(id+".pdf");
    }

    static ResponseStatusException unavailable() {
        return new ResponseStatusException(SERVICE_UNAVAILABLE,"Private document storage is unavailable.");
    }

    void write(UUID id, byte[] data) {
        if (remote()) {
            // The current transaction already inserted this owner's metadata.
            db.sql("select singleton from cloud_storage_usage where singleton for update").query(Boolean.class).single();
            long used=db.sql("select coalesce(sum(size_bytes),0) from resumes").query(Long.class).single();
            if (used>512L*1024*1024) throw unavailable();
            cloud.write(id,data);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status==STATUS_ROLLED_BACK && !cloud.remove(id)) {
                        separate.executeWithoutResult(tx -> db.sql("""
                            insert into pending_file_deletions(object_id) values (?) on conflict do nothing
                            """).param(id).update());
                    }
                }
            });
            return;
        }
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
        if (remote()) {
            // Reserve before the transfer, including failed attempts. Enforce across restarts.
            separate.executeWithoutResult(tx -> {
                int count=db.sql("""
                    update cloud_storage_usage
                       set usage_day=(now() at time zone 'UTC')::date,
                           downloads=case when usage_day=(now() at time zone 'UTC')::date then downloads+1 else 1 end
                     where singleton and (usage_day<>(now() at time zone 'UTC')::date or downloads<40)
                    """).update();
                if (count!=1) throw new ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "Private document transfer limit reached. Try again tomorrow.");
            });
            return cloud.read(id);
        }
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
        if (directory==null && !remote()) return;
        var ids = db.sql("select object_id from pending_file_deletions order by queued_at limit 100")
            .query(UUID.class).list();
        for (UUID id : ids) {
            if (remote() ? cloud.remove(id) : remove(path(id))) db.sql("delete from pending_file_deletions where object_id=?").param(id).update();
        }
    }
}
