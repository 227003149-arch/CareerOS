package com.careeros.application;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;
import static com.careeros.application.ApplicationService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/applications")
class ApplicationController {
    private final ApplicationService service;
    ApplicationController(ApplicationService service) { this.service = service; }

    @GetMapping
    Board list(Principal user, @RequestParam(defaultValue="") String q,
               @RequestParam(defaultValue="") String location, @RequestParam(defaultValue="") String employmentType,
               @RequestParam(required=false) Stage status, @RequestParam(defaultValue="updatedAt") String sort,
               @RequestParam(defaultValue="DESC") Sort.Direction direction,
               @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(owner(user),q,location,employmentType,status,sort,direction,page,size);
    }

    @PostMapping @ResponseStatus(CREATED)
    ApplicationView create(Principal user, @Valid @RequestBody ApplicationInput input) {
        return service.save(owner(user),null,input);
    }

    @GetMapping("/{id}")
    ApplicationView read(Principal user, @PathVariable UUID id) { return service.get(owner(user),id); }

    @PutMapping("/{id}")
    ApplicationView update(Principal user, @PathVariable UUID id, @Valid @RequestBody ApplicationInput input) {
        return service.save(owner(user),id,input);
    }

    @PatchMapping("/{id}/status")
    ApplicationView move(Principal user, @PathVariable UUID id, @Valid @RequestBody StageChange change) {
        return service.move(owner(user),id,change.status());
    }

    @GetMapping("/{id}/history")
    PageResult<HistoryRepository.Entry> history(Principal user, @PathVariable UUID id,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.changes(owner(user),id,page,size);
    }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void delete(Principal user, @PathVariable UUID id) { service.remove(owner(user),id); }
}
