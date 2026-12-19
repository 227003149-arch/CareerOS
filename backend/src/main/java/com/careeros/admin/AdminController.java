package com.careeros.admin;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import static com.careeros.admin.AdminService.*;
import static com.careeros.common.Workspace.owner;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/v1/admin")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="accessToken")
class AdminController {
    record AccountChange(@NotNull Status status) {}
    record Review(@NotNull Decision decision) {}
    private final AdminService service;
    AdminController(AdminService service) { this.service=service; }

    @GetMapping("/overview")
    Overview overview() { return service.overview(); }

    @GetMapping("/users")
    PageResult<Member> members(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String status,
                               @RequestParam(defaultValue="0") int page) { return service.users(q,status,page); }

    @PatchMapping("/users/{id}") @ResponseStatus(NO_CONTENT)
    void change(Principal p,@PathVariable UUID id,@Valid @RequestBody AccountChange data) {
        service.change(owner(p),id,data.status());
    }

    @GetMapping("/reports")
    PageResult<Complaint> reports(@RequestParam(defaultValue="0") int page) { return service.reports(page); }

    @PatchMapping("/reports/{id}") @ResponseStatus(NO_CONTENT)
    void resolve(Principal p,@PathVariable UUID id,@Valid @RequestBody Review data) {
        service.resolve(owner(p),id,data.decision());
    }

    @GetMapping("/audit")
    PageResult<Audit> audit(@RequestParam(defaultValue="0") int page) { return service.history(page); }
}
