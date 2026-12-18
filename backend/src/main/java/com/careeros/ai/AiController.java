package com.careeros.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;

@RestController
@RequestMapping("/api/v1/ai")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="accessToken")
class AiController {
    record Consent(@NotNull Boolean localConsent) {}
    record Search(@NotBlank @Size(max=512) String query) {}
    private final AiPolicy policy;
    private final ResumeIndex index;

    AiController(AiPolicy policy, ResumeIndex index) {
        this.policy=policy;
        this.index=index;
    }

    @GetMapping("/settings")
    AiPolicy.Settings settings(Principal principal) { return policy.settings(owner(principal)); }

    @PutMapping("/settings")
    AiPolicy.Settings consent(Principal principal, @Valid @RequestBody Consent body) {
        return policy.consent(owner(principal),body.localConsent());
    }

    @PostMapping("/resumes/{version}/index")
    ResumeIndex.Indexed index(Principal principal, @PathVariable UUID version) {
        return index.index(owner(principal),version);
    }

    @PostMapping("/resumes/{version}/search")
    List<VectorRepository.Hit> search(Principal principal, @PathVariable UUID version, @Valid @RequestBody Search body) {
        return index.search(owner(principal),version,body.query());
    }

    @DeleteMapping("/resumes/{version}/index")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    void remove(Principal principal, @PathVariable UUID version) { index.remove(owner(principal),version); }
}
