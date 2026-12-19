package com.careeros.application;

import com.careeros.common.PageResult;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.careeros.common.Workspace.*;

@Service
@Transactional(readOnly = true)
public class ApplicationService {
    record ApplicationInput(@NotBlank @Size(max=160) String company, @NotBlank @Size(max=180) String jobTitle,
                 @Size(max=20000) String description, @Size(max=2048) String jobUrl,
                 @Size(max=160) String location, @Size(max=60) String employmentType,
                 LocalDate appliedOn, LocalDate deadline, @Size(max=120) String salary,
                 @Size(max=120) String source, @NotNull Stage status,
                 @Size(max=10000) String notes, UUID resumeId) {}
    record ApplicationView(UUID id, String company, String jobTitle, String description, String jobUrl, String location,
                String employmentType, LocalDate appliedOn, LocalDate deadline, String salary, String source,
                Stage status, String notes, UUID resumeId, Instant createdAt, Instant updatedAt) {
        static ApplicationView from(JobApplication a) {
            return new ApplicationView(a.id,a.company,a.jobTitle,a.description,a.jobUrl,a.location,a.employmentType,
                a.appliedOn,a.deadline,a.salary,a.source,a.status,a.notes,a.resumeId,a.createdAt,a.updatedAt);
        }
    }
    record Board(PageResult<ApplicationView> results, Map<Stage, Long> counts) {}
    record StageChange(@NotNull Stage status) {}

    private static final Set<String> SORTS = Set.of("updatedAt","createdAt","company","jobTitle","status","deadline","appliedOn");
    private final ApplicationRepository applications;
    private final HistoryRepository history;

    ApplicationService(ApplicationRepository applications, HistoryRepository history) {
        this.applications = applications;
        this.history = history;
    }

    private String filter(String value) {
        if (value.length() > 200) throw invalid("Filter is too long.");
        return value.strip().toLowerCase(Locale.ROOT);
    }

    Board list(UUID user, String term, String place, String employmentType, Stage status, String sort,
               Sort.Direction direction, int page, int size) {
        PageResult.offset(page, size);
        if (!SORTS.contains(sort)) throw invalid("Unsupported sort field.");
        var request = PageRequest.of(page, size, Sort.by(direction, sort).and(Sort.by("id")));
        String q = filter(term), location = filter(place), type = filter(employmentType);
        var found = applications.search(user,q,location,type,status,request).map(ApplicationView::from);
        Map<Stage,Long> counts = new EnumMap<>(Stage.class);
        for (Stage stage : Stage.values()) counts.put(stage,0L);
        for (var count : applications.counts(user,q,location,type)) counts.put(count.getStage(),count.getTotal());
        return new Board(PageResult.of(found.getContent(),page,size,found.getTotalElements()),counts);
    }

    ApplicationView get(UUID user, UUID id) {
        return ApplicationView.from(applications.findByUserIdAndId(user,id).orElseThrow(() -> missing()));
    }

    private JobApplication lock(UUID user, UUID id) {
        return applications.lock(user,id).orElseThrow(() -> missing());
    }

    @Transactional
    ApplicationView save(UUID user, UUID id, ApplicationInput data) {
        https(data.jobUrl());
        if (data.resumeId()!=null) history.checkResume(user,data.resumeId());
        var a = id==null ? new JobApplication() : lock(user,id);
        a.userId = user;
        a.company = data.company().strip();
        a.jobTitle = data.jobTitle().strip();
        a.description = data.description();
        a.jobUrl = data.jobUrl();
        a.location = data.location();
        a.employmentType = data.employmentType();
        a.appliedOn = data.appliedOn();
        a.deadline = data.deadline();
        a.salary = data.salary();
        a.source = data.source();
        a.notes = data.notes();
        a.resumeId = data.resumeId();
        return persist(a,data.status());
    }

    @Transactional
    public UUID track(UUID user,String company,String title,String description,String url,String location,String source) {
        return save(user,null,new ApplicationInput(company,title,description,url,location,null,null,null,null,
            source,Stage.SAVED,null,null)).id();
    }

    @Transactional
    ApplicationView move(UUID user, UUID id, Stage stage) {
        return persist(lock(user,id),stage);
    }

    private ApplicationView persist(JobApplication a, Stage next) {
        boolean changed = a.status != next;
        a.status = next;
        a.updatedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        if (a.createdAt==null) a.createdAt = a.updatedAt;
        applications.saveAndFlush(a);
        if (changed) history.add(a.userId,a.id,next);
        return ApplicationView.from(a);
    }

    PageResult<HistoryRepository.Entry> changes(UUID user, UUID id, int page, int size) {
        get(user,id);
        return history.list(user,id,page,size);
    }

    @Transactional
    void remove(UUID user, UUID id) {
        applications.delete(lock(user,id));
    }
}
