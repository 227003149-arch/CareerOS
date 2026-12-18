package com.careeros.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/me")
class ProfileController {
    private final ProfileService profiles;

    ProfileController(ProfileService profiles) { this.profiles=profiles; }

    @GetMapping
    ProfileService.Account read(@AuthenticationPrincipal Jwt jwt) {
        return profiles.read(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/export")
    ProfileService.Export export(@AuthenticationPrincipal Jwt jwt) {
        return profiles.export(UUID.fromString(jwt.getSubject()));
    }

    @PutMapping
    ProfileService.Account save(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Profile profile) {
        return profiles.save(UUID.fromString(jwt.getSubject()),profile);
    }
}

record Profile(@NotBlank @Size(max=100) String fullName, @Size(max=120) String education,
    @Size(max=150) String college, @Min(1900) @Max(2100) Integer graduationYear,
    @Size(max=500) String interests, @Size(max=300) String preferredRoles,
    @Size(max=120) String location, @Size(max=80) String experience,
    @Size(max=500) String technicalSkills, @Size(max=300) String github,
    @Size(max=300) String linkedin, @Size(max=300) String portfolio,
    @Size(max=180000) String picture) {}
