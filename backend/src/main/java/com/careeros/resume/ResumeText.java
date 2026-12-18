package com.careeros.resume;

import java.util.UUID;
import org.springframework.stereotype.Service;

/** Owner and checksum checks stay in the résumé module. */
@Service
public class ResumeText {
    private final ResumeService service;
    ResumeText(ResumeService service) { this.service = service; }

    public String read(UUID owner, UUID version) {
        return service.text(owner,version).text();
    }
}
