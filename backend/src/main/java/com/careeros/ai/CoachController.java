package com.careeros.ai;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

import static com.careeros.ai.CoachStore.*;
import static com.careeros.common.Workspace.owner;

@RestController
@RequestMapping("/api/v1/ai/coach")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="accessToken")
class CoachController {
    record Analysis(@NotNull UUID resumeId, @Size(max=6000) String job) {}
    record Start(@NotBlank @Size(max=100) String role,@NotBlank @Size(max=100) String subject,
                 @NotNull Practice.Type type,@NotNull Practice.Level level,@Min(1) @Max(3) int count) {}
    record Answer(@PositiveOrZero int revision,@NotBlank @Size(max=1800) String answer) {}
    record Roadmap(@NotBlank @Size(max=100) String role,@NotBlank @Size(max=80) String experience,
                   @NotBlank @Size(max=400) String goal,@NotBlank @Size(max=500) String topics,
                   @Min(1) @Max(40) int weeklyHours, UUID replaceId, @PositiveOrZero Integer revision) {
        Roadmap { if (revision==null) revision=0; }
    }
    record Progress(@PositiveOrZero int revision,@PositiveOrZero int step,@NotNull Boolean completed) {}
    record Message(@NotBlank @Size(max=350) String question,UUID resumeId,UUID threadId,@PositiveOrZero Integer revision) {
        Message { if (revision==null) revision=0; }
    }

    private final CoachService service;
    CoachController(CoachService service) { this.service=service; }

    @GetMapping("/{kind}")
    PageResult<Head> list(Principal p,@PathVariable Kind kind,@RequestParam(defaultValue="0") int page) {
        return service.list(owner(p),kind,page);
    }
    @GetMapping("/{kind}/{id}")
    Entry detail(Principal p,@PathVariable Kind kind,@PathVariable UUID id) {
        return service.detail(owner(p),kind,id);
    }
    @DeleteMapping("/{kind}/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    void delete(Principal p,@PathVariable Kind kind,@PathVariable UUID id) {
        service.delete(owner(p),kind,id);
    }
    @PostMapping("/analysis/{kind}")
    Entry analyze(Principal p,@PathVariable Kind kind,@Valid @RequestBody Analysis input) {
        return service.analyze(owner(p),kind,input);
    }
    @PostMapping("/practice")
    Entry start(Principal p,@Valid @RequestBody Start input) { return service.start(owner(p),input); }
    @PostMapping("/practice/{id}/answer")
    Entry answer(Principal p,@PathVariable UUID id,@Valid @RequestBody Answer input) {
        return service.answer(owner(p),id,input);
    }
    @PostMapping("/roadmaps")
    Entry plan(Principal p,@Valid @RequestBody Roadmap input) { return service.plan(owner(p),input); }
    @PatchMapping("/roadmaps/{id}")
    Entry progress(Principal p,@PathVariable UUID id,@Valid @RequestBody Progress input) {
        return service.progress(owner(p),id,input);
    }
    @PostMapping("/chat")
    Entry chat(Principal p,@Valid @RequestBody Message input) { return service.chat(owner(p),input); }
}
