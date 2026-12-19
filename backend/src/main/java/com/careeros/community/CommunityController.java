package com.careeros.community;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;
import static com.careeros.community.CommunityService.*;
import static com.careeros.common.Workspace.owner;

@RestController
@RequestMapping("/api/v1/community")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="accessToken")
class CommunityController {
    record Text(@NotBlank @Size(max=2000) String body) {}
    record ProfileInput(@NotBlank @Size(max=50) @Pattern(regexp="[\\p{L}\\p{N} _.-]+") String alias,
                        @NotBlank @Size(max=500) String body,@AssertTrue @NotNull Boolean publish) {}
    record Report(@NotNull Reason reason) {}
    private final CommunityService service;
    CommunityController(CommunityService service) { this.service=service; }

    @GetMapping("/profile")
    Map<String,Optional<Card>> profile(Principal p) { return Map.of("profile",service.mine(owner(p))); }

    @PostMapping("/profile") @ResponseStatus(CREATED)
    Map<String,UUID> publish(Principal p,@Valid @RequestBody ProfileInput data) {
        return Map.of("id",service.publish(owner(p),data.alias(),null,data.body()));
    }

    @GetMapping("/posts")
    PageResult<Item> posts(Principal p,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page,
                           @RequestParam(defaultValue="false") boolean mine) {
        return service.list(owner(p),"POST",null,q,page,mine);
    }

    @GetMapping("/people")
    PageResult<Item> people(Principal p,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page) {
        return service.list(owner(p),"PROFILE",null,q,page,false);
    }

    @PostMapping("/posts") @ResponseStatus(CREATED)
    Map<String,UUID> post(Principal p,@Valid @RequestBody Text data) {
        return Map.of("id",service.publish(owner(p),null,null,data.body()));
    }

    @GetMapping("/posts/{id}/comments")
    PageResult<Item> replies(Principal p,@PathVariable UUID id,@RequestParam(defaultValue="0") int page) {
        return service.list(owner(p),"COMMENT",id,"",page,false);
    }

    @PostMapping("/posts/{id}/comments") @ResponseStatus(CREATED)
    Map<String,UUID> comment(Principal p,@PathVariable UUID id,@Valid @RequestBody Text data) {
        return Map.of("id",service.publish(owner(p),null,id,data.body()));
    }

    @PutMapping("/posts/{id}/like") @ResponseStatus(NO_CONTENT)
    void like(Principal p,@PathVariable UUID id) { service.like(owner(p),id,true); }

    @DeleteMapping("/posts/{id}/like") @ResponseStatus(NO_CONTENT)
    void unlike(Principal p,@PathVariable UUID id) { service.like(owner(p),id,false); }

    @PostMapping("/{id}/reports") @ResponseStatus(CREATED)
    void report(Principal p,@PathVariable UUID id,@Valid @RequestBody Report data) {
        service.report(owner(p),id,data.reason());
    }

    @DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void remove(Principal p,@PathVariable UUID id) { service.delete(owner(p),id); }
}

@RestController
class PublicCardController {
    private final CommunityService service;
    PublicCardController(CommunityService service) { this.service=service; }

    @GetMapping("/api/v1/public/profiles/{id}")
    Card publicCard(@PathVariable UUID id) { return service.profile(id); }
}
