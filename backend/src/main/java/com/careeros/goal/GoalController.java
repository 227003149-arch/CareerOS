package com.careeros.goal;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;
import static com.careeros.goal.GoalService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/goals")
class GoalController {
    private final GoalService service;
    GoalController(GoalService service) { this.service = service; }

    @GetMapping
    PageResult<GoalView> list(Principal user,
            @RequestParam(required=false) Boolean completed,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(owner(user),completed,page,size);
    }

    @GetMapping("/{id}")
    GoalView read(Principal user, @PathVariable UUID id) { return service.get(owner(user),id); }

    @PostMapping @ResponseStatus(CREATED)
    GoalView create(Principal user, @Valid @RequestBody GoalInput input) {
        return service.save(owner(user),null,input);
    }

    @PutMapping("/{id}")
    GoalView edit(Principal user, @PathVariable UUID id, @Valid @RequestBody GoalInput input) {
        return service.save(owner(user),id,input);
    }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void delete(Principal user, @PathVariable UUID id) { service.remove(owner(user),id); }

    @PatchMapping("/{id}/milestones/{milestoneId}")
    GoalView complete(Principal user, @PathVariable UUID id, @PathVariable UUID milestoneId,
                  @Valid @RequestBody Completion change) {
        return service.complete(owner(user),id,milestoneId,change.completed());
    }
}
