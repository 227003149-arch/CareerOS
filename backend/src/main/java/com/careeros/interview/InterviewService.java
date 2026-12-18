package com.careeros.interview;

import com.careeros.common.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class InterviewService {
    enum Status { SCHEDULED, COMPLETED, CANCELLED, NO_SHOW }
    record InterviewInput(@NotNull UUID applicationId, @NotNull OffsetDateTime startsAt,
                 @NotBlank @Size(max=80) String timeZone, @NotBlank @Size(max=100) String round,
                 @NotBlank @Size(max=80) String type, @Size(max=2048) String meetingUrl,
                 @NotNull Status status, @Size(max=10000) String preparationNotes,
                 @Size(max=10000) String feedback, @Size(max=120) String result,
                 @Min(1) @Max(10080) Integer reminderMinutes) {}
    record InterviewView(UUID id, UUID applicationId, String company, String jobTitle, OffsetDateTime startsAt,
                String timeZone, String round, String type, String meetingUrl, String status,
                String preparationNotes, String feedback, String result, Integer reminderMinutes) {}

    private final InterviewRepository repository;
    InterviewService(InterviewRepository repository) { this.repository = repository; }

    PageResult<InterviewView> list(UUID user, OffsetDateTime from, OffsetDateTime to, UUID application,
                          boolean upcoming, int page, int size) {
        if (from!=null && to!=null && !to.isAfter(from)) throw Workspace.invalid("End must follow start.");
        if (upcoming) {
            var now = OffsetDateTime.now(ZoneOffset.UTC);
            if (from==null || from.isBefore(now)) from = now;
        }
        return repository.list(user,from,to,application,upcoming,page,size);
    }

    InterviewView get(UUID user, UUID id) { return repository.get(user,id); }

    @Transactional
    InterviewView save(UUID user, UUID id, InterviewInput input) {
        Workspace.zone(input.timeZone());
        Workspace.https(input.meetingUrl());
        repository.checkApplication(user,input.applicationId());
        return get(user,repository.save(user,id,input));
    }

    @Transactional
    void remove(UUID user, UUID id) { repository.delete(user,id); }
}
