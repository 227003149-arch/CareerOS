package com.careeros.dashboard;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;

import static com.careeros.common.Workspace.owner;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/dashboard")
class DashboardController {
    private final DashboardService dashboard;
    DashboardController(DashboardService dashboard) { this.dashboard = dashboard; }

    @GetMapping
    DashboardService.Summary get(Principal user) { return dashboard.summary(owner(user)); }
}
