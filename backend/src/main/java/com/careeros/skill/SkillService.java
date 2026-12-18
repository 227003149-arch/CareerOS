package com.careeros.skill;

import com.careeros.common.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class SkillService {
    enum Proficiency { BEGINNER, INTERMEDIATE, ADVANCED }
    enum LearningStatus { NOT_STARTED, IN_PROGRESS, COMPLETED }
    record SkillInput(@NotBlank @Size(max=120) String name, @NotBlank @Size(max=100) String category,
                 @NotNull Proficiency proficiency, @NotNull @Min(0) @Max(100) Integer progress,
                 LocalDate targetDate, @Size(max=20) List<@NotBlank @Size(max=2048) String> resources,
                 @Size(max=20) List<@NotBlank @Size(max=120) String> requiredFor) {}
    record SkillView(UUID id, String name, String category, String proficiency, int progress, LearningStatus status,
                LocalDate targetDate, List<String> resources, List<String> requiredFor) {}

    private final SkillRepository repository;
    SkillService(SkillRepository repository) { this.repository = repository; }

    private List<SkillView> views(UUID user, List<SkillRepository.Skill> skills) {
        if (skills.isEmpty()) return List.of();
        var ids = skills.stream().map(SkillRepository.Skill::id).toList();
        var resources = repository.resources(user,ids);
        var roles = repository.roles(user,ids);
        return skills.stream().map(s -> {
            var status = switch (s.progress()) {
                case 0 -> LearningStatus.NOT_STARTED;
                case 100 -> LearningStatus.COMPLETED;
                default -> LearningStatus.IN_PROGRESS;
            };
            return new SkillView(s.id(),s.name(),s.category(),s.proficiency(),s.progress(),status,s.targetDate(),
                resources.getOrDefault(s.id(),List.of()),roles.getOrDefault(s.id(),List.of()));
        }).toList();
    }

    PageResult<SkillView> list(UUID user, String role, String category, LearningStatus status, int page, int size) {
        var result = repository.list(user,role,category,status,page,size);
        return PageResult.of(views(user,result.items()),page,size,result.totalElements());
    }

    SkillView get(UUID user, UUID id) { return views(user,List.of(repository.get(user,id))).getFirst(); }

    @Transactional
    SkillView save(UUID user, UUID id, SkillInput input) {
        var resources = input.resources()==null ? List.<String>of() : input.resources().stream().distinct().toList();
        resources.forEach(Workspace::https);
        var roles = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        if (input.requiredFor()!=null) input.requiredFor().forEach(role -> roles.add(role.strip()));
        var key = repository.save(user,id,input);
        repository.replaceLinks(user,key,resources,roles);
        return get(user,key);
    }

    @Transactional
    void remove(UUID user, UUID id) { repository.delete(user,id); }
}
