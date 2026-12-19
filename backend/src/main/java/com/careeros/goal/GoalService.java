package com.careeros.goal;

import com.careeros.common.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class GoalService {
    enum Priority { LOW, MEDIUM, HIGH }
    record Step(@NotBlank @Size(max=180) String title, Boolean completed) {
        Step { completed = Boolean.TRUE.equals(completed); }
    }
    record GoalInput(@NotBlank @Size(max=180) String title, @NotBlank @Size(max=100) String category,
                 @NotNull Priority priority, LocalDate deadline, @Min(0) @Max(100) Integer progress,
                 @Size(max=50) List<@NotNull @Valid Step> milestones) {}
    record Completion(@NotNull Boolean completed) {}
    record GoalView(UUID id, String title, String category, String priority, LocalDate deadline, int progress,
                boolean completed, List<GoalRepository.Milestone> milestones) {}

    private final GoalRepository repository;
    GoalService(GoalRepository repository) { this.repository = repository; }

    private List<GoalView> views(UUID user, List<GoalRepository.Goal> goals) {
        if (goals.isEmpty()) return List.of();
        var steps = repository.steps(user,goals.stream().map(GoalRepository.Goal::id).toList());
        return goals.stream().map(g -> new GoalView(g.id(),g.title(),g.category(),g.priority(),g.deadline(),
            g.progress(),g.progress()==100,steps.getOrDefault(g.id(),List.of()))).toList();
    }

    PageResult<GoalView> list(UUID user, Boolean completed, int page, int size) {
        var result = repository.list(user,completed,page,size);
        return PageResult.of(views(user,result.items()),page,size,result.totalElements());
    }

    GoalView get(UUID user, UUID id) { return views(user,List.of(repository.get(user,id))).getFirst(); }

    @Transactional
    GoalView save(UUID user, UUID id, GoalInput input) {
        List<Step> steps = input.milestones()==null ? List.of() : input.milestones();
        int progress = steps.isEmpty() ? Objects.requireNonNullElse(input.progress(),0)
            : percent(steps.stream().filter(Step::completed).count(),steps.size());
        var key = repository.save(user,id,input,progress);
        repository.replace(user,key,steps);
        return get(user,key);
    }

    private int percent(long done, int total) { return (int)(100 * done / total); }

    @Transactional
    GoalView complete(UUID user, UUID id, UUID step, boolean completed) {
        repository.lock(user,id);
        repository.mark(user,id,step,completed);
        var steps = repository.steps(user,List.of(id)).get(id);
        repository.progress(user,id,percent(steps.stream().filter(GoalRepository.Milestone::completed).count(),steps.size()));
        return get(user,id);
    }

    @Transactional
    void remove(UUID user, UUID id) { repository.delete(user,id); }
}
