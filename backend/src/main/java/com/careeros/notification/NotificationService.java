package com.careeros.notification;

import com.careeros.auth.AccountEvent;
import com.careeros.common.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationService {
    public record Preferences(@NotBlank @Size(max=80) String timeZone, @NotNull Boolean interviews,
                              @NotNull Boolean applications, @NotNull Boolean goals, @NotNull Boolean learning,
                              @NotNull Boolean accountEvents,Boolean recommendations,Boolean community) {
        public Preferences {
            if (recommendations==null) recommendations=true;
            if (community==null) community=true;
        }
    }
    record Notice(UUID id, String category, UUID sourceId, String message, OffsetDateTime readAt,
                  OffsetDateTime createdAt) {}
    record Inbox(PageResult<Notice> results, long unread) {}

    private final NotificationRepository repository;
    private final com.careeros.job.JobService jobs;
    NotificationService(NotificationRepository repository,com.careeros.job.JobService jobs) {
        this.repository=repository;
        this.jobs=jobs;
    }

    private void reconcile(UUID user,Preferences prefs,LocalDate day) {
        repository.reconcile(user,prefs,day);
        repository.recommend(user,prefs.recommendations()?jobs.suggestions(user):java.util.List.of());
    }

    @Transactional(readOnly = true)
    public Preferences preferences(UUID user) {
        return repository.preferences(user).orElse(new Preferences("UTC",true,true,true,true,true,true,true));
    }

    Preferences save(UUID user, Preferences input) {
        var zone = Workspace.zone(input.timeZone());
        repository.lock(user);
        repository.save(user,input);
        reconcile(user,input,LocalDate.now(zone));
        return input;
    }

    @EventListener
    public void accountChanged(AccountEvent event) {
        if (preferences(event.userId()).accountEvents()) repository.account(event.userId(),event.message());
    }

    // Re-evaluate on demand so waking from sleep needs no job runner.
    public long refresh(UUID user) {
        repository.lock(user);
        var settings = preferences(user);
        reconcile(user,settings,LocalDate.now(Workspace.zone(settings.timeZone())));
        return repository.unread(user);
    }

    Inbox inbox(UUID user, boolean unreadOnly, int page, int size) {
        long unread = refresh(user);
        return new Inbox(repository.list(user,unreadOnly,page,size),unread);
    }

    void mark(UUID user, UUID id, boolean read) { repository.mark(user,id,read); }

    void readAll(UUID user) {
        refresh(user);
        repository.readAll(user);
    }
}
