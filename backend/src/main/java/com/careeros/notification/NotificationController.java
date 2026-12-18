package com.careeros.notification;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;
import static com.careeros.notification.NotificationService.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/notifications")
class NotificationController {
    record ReadChange(@NotNull Boolean read) {}
    private final NotificationService service;
    NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    Inbox inbox(Principal user, @RequestParam(defaultValue="false") boolean unreadOnly,
                @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.inbox(owner(user),unreadOnly,page,size);
    }

    @GetMapping("/preferences")
    Preferences preferences(Principal user) { return service.preferences(owner(user)); }

    @PutMapping("/preferences")
    Preferences update(Principal user, @Valid @RequestBody Preferences preferences) {
        return service.save(owner(user),preferences);
    }

    @PatchMapping("/{id}") @ResponseStatus(NO_CONTENT)
    void mark(Principal user, @PathVariable UUID id, @Valid @RequestBody ReadChange change) {
        service.mark(owner(user),id,change.read());
    }

    @PostMapping("/read-all") @ResponseStatus(NO_CONTENT)
    void readAll(Principal user) { service.readAll(owner(user)); }
}
