package com.careeros.interview;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;
import static com.careeros.interview.InterviewService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/interviews")
class InterviewController {
    private final InterviewService service;
    InterviewController(InterviewService service) { this.service = service; }

    @GetMapping
    PageResult<InterviewView> list(Principal user,
            @RequestParam(required=false) OffsetDateTime from, @RequestParam(required=false) OffsetDateTime to,
            @RequestParam(required=false) UUID applicationId, @RequestParam(defaultValue="false") boolean upcoming,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(owner(user),from,to,applicationId,upcoming,page,size);
    }

    @GetMapping("/{id}")
    InterviewView read(Principal user, @PathVariable UUID id) { return service.get(owner(user),id); }

    @PostMapping @ResponseStatus(CREATED)
    InterviewView create(Principal user, @Valid @RequestBody InterviewInput input) {
        return service.save(owner(user),null,input);
    }

    @PutMapping("/{id}")
    InterviewView edit(Principal user, @PathVariable UUID id, @Valid @RequestBody InterviewInput input) {
        return service.save(owner(user),id,input);
    }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void delete(Principal user, @PathVariable UUID id) { service.remove(owner(user),id); }
}
