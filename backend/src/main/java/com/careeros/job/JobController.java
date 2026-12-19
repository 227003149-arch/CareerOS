package com.careeros.job;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import static com.careeros.common.Workspace.owner;
import static com.careeros.job.JobService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/v1/jobs")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="accessToken")
class JobController {
    private final JobService service;
    JobController(JobService service) { this.service=service; }

    @GetMapping
    Search list(Principal p,@RequestParam(defaultValue="ALL") View view,@RequestParam(defaultValue="") String q,
        @RequestParam(defaultValue="") String role,@RequestParam(defaultValue="") String location,
        @RequestParam(defaultValue="") String experience,@RequestParam(required=false) Boolean remote,
        @RequestParam(defaultValue="0") int page) {
        return service.search(owner(p),view,q,role,location,experience,remote,page);
    }

    @PostMapping("/feed")
    JobRepository.Feed refresh() { return service.refresh(); }

    @PostMapping @ResponseStatus(CREATED)
    Map<String,UUID> add(Principal p,@Valid @RequestBody ImportJob data) { return Map.of("id",service.add(owner(p),data)); }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void remove(Principal p,@PathVariable UUID id) { service.remove(owner(p),id); }

    @PutMapping("/{id}/saved") @ResponseStatus(NO_CONTENT)
    void save(Principal p,@PathVariable UUID id) { service.save(owner(p),id,true); }

    @DeleteMapping("/{id}/saved") @ResponseStatus(NO_CONTENT)
    void unsave(Principal p,@PathVariable UUID id) { service.save(owner(p),id,false); }

    @PostMapping("/{id}/track")
    Map<String,UUID> track(Principal p,@PathVariable UUID id) { return Map.of("id",service.track(owner(p),id)); }

    @PostMapping("/{id}/explain")
    Map<String,String> explain(Principal p,@PathVariable UUID id) { return Map.of("advice",service.explain(owner(p),id)); }
}
