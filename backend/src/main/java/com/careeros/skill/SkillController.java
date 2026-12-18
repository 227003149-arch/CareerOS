package com.careeros.skill;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;
import static com.careeros.skill.SkillService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/skills")
class SkillController {
    private final SkillService service;
    SkillController(SkillService service) { this.service = service; }

    @GetMapping
    PageResult<SkillView> list(Principal user,
            @RequestParam(required=false) String role, @RequestParam(required=false) String category,
            @RequestParam(required=false) LearningStatus status,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(owner(user),role,category,status,page,size);
    }

    @GetMapping("/{id}")
    SkillView read(Principal user, @PathVariable UUID id) { return service.get(owner(user),id); }

    @PostMapping @ResponseStatus(CREATED)
    SkillView create(Principal user, @Valid @RequestBody SkillInput input) {
        return service.save(owner(user),null,input);
    }

    @PutMapping("/{id}")
    SkillView edit(Principal user, @PathVariable UUID id, @Valid @RequestBody SkillInput input) {
        return service.save(owner(user),id,input);
    }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void delete(Principal user, @PathVariable UUID id) { service.remove(owner(user),id); }
}
