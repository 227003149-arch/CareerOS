package com.careeros.resume;

import com.careeros.common.PageResult;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import static com.careeros.common.Workspace.owner;
import static com.careeros.resume.ResumeService.*;

@RestController
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/resumes")
class ResumeController {
    private final ResumeService service;
    ResumeController(ResumeService service) { this.service = service; }

    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ResumeView upload(Principal user, @RequestParam String name, @RequestParam(required=false) UUID seriesId,
                @RequestParam(defaultValue="false") boolean makeDefault, @RequestPart MultipartFile file,
                     @RequestParam(defaultValue="false") boolean storageConsent) {
        return service.upload(owner(user),name,seriesId,makeDefault,file,storageConsent);
    }

    @GetMapping
    PageResult<ResumeView> list(Principal user, @RequestParam(required=false) UUID seriesId,
                          @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(owner(user),seriesId,page,size);
    }

    @GetMapping("/usage")
    Usage usage(Principal user) { return service.usage(owner(user)); }

    @GetMapping("/{id}")
    ResumeView get(Principal user, @PathVariable UUID id) { return service.get(owner(user),id); }

    @PatchMapping("/{id}")
    ResumeView rename(Principal user, @PathVariable UUID id, @Valid @RequestBody Rename body) {
        return service.rename(owner(user),id,body.name());
    }

    @PutMapping("/{id}/default")
    ResumeView makeDefault(Principal user, @PathVariable UUID id) { return service.makeDefault(owner(user),id); }

    @PostMapping("/{id}/link")
    DownloadLinks.Link link(Principal user, @PathVariable UUID id) { return service.link(owner(user),id); }

    @GetMapping("/{id}/download")
    ResponseEntity<byte[]> download(Principal user, @PathVariable UUID id, @RequestParam long expires,
                                    @RequestParam String signature) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"resume.pdf\"")
            .body(service.download(owner(user),id,expires,signature));
    }

    @GetMapping("/{id}/text")
    Text extract(Principal user, @PathVariable UUID id) { return service.text(owner(user),id); }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Principal user, @PathVariable UUID id) { service.remove(owner(user),id); }
}
