package com.careeros.resume;

import com.careeros.common.*;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly = true)
class ResumeService {
    static final int MAX_BYTES = 2 * 1024 * 1024;
    record ResumeView(UUID id, UUID seriesId, int version, String name, boolean isDefault, int sizeBytes,
                OffsetDateTime createdAt) {}
    record Rename(@NotBlank @Size(max=120) String name) {}
    record Usage(long usedBytes, long quotaBytes, boolean cloudStorage) {}
    record Text(String text) {}

    private final ResumeRepository repository;
    private final PrivateFiles files;
    private final DownloadLinks links;
    private final long quota;

    ResumeService(ResumeRepository repository, PrivateFiles files, DownloadLinks links,
                  @Value("${careeros.resume-quota-bytes}") long quota) {
        this.repository = repository;
        this.files = files;
        this.links = links;
        this.quota = quota;
    }

    PageResult<ResumeView> list(UUID user, UUID series, int page, int size) {
        return repository.list(user,series,page,size);
    }

    ResumeView get(UUID user, UUID id) { return repository.get(user,id); }

    Usage usage(UUID user) { return new Usage(repository.usage(user),quota,files.remote()); }

    @Transactional
    ResumeView upload(UUID user, String name, UUID series, boolean makeDefault, MultipartFile file, boolean storageConsent) {
        if (files.remote() && !storageConsent) throw Workspace.invalid("Confirm private cloud storage before uploading.");
        if (name.isBlank() || name.length()>120) throw Workspace.invalid("Provide a name of at most 120 characters.");
        if (file.getSize()>MAX_BYTES)
            throw new ResponseStatusException(PAYLOAD_TOO_LARGE,"PDF exceeds 2 MiB.");
        if (!"application/pdf".equalsIgnoreCase(file.getContentType()) || file.getOriginalFilename()==null ||
            !file.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".pdf"))
            throw new ResponseStatusException(UNSUPPORTED_MEDIA_TYPE,"Upload a PDF file.");
        byte[] data;
        try { data = file.getBytes(); }
        catch (IOException e) { throw Workspace.invalid("Cannot read the uploaded file."); }
        PdfDocuments.parse(data,false);

        // Serialize quota checks, version assignment and default selection for one owner.
        repository.lockOwner(user);
        long used = repository.usage(user);
        if (used+data.length>quota) throw new ResponseStatusException(CONFLICT,"Resume storage quota exceeded.");
        UUID id = UUID.randomUUID();
        var next = repository.next(user,series);
        if (makeDefault) repository.clearDefault(user);
        repository.add(user,id,next,name.strip(),data.length,PdfDocuments.checksum(data),makeDefault || used==0);
        files.write(id,data);
        return get(user,id);
    }

    @Transactional
    ResumeView rename(UUID user, UUID id, String name) {
        repository.rename(user,id,name.strip());
        return get(user,id);
    }

    @Transactional
    ResumeView makeDefault(UUID user, UUID id) {
        repository.lockOwner(user);
        get(user,id);
        repository.clearDefault(user);
        repository.setDefault(user,id);
        return get(user,id);
    }

    DownloadLinks.Link link(UUID user, UUID id) {
        get(user,id);
        return links.issue(user,id);
    }

    private byte[] bytes(UUID user, UUID id) {
        String checksum = repository.checksum(user,id);
        var data = files.read(id);
        if (!checksum.equals(PdfDocuments.checksum(data)))
            throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Document integrity check failed.");
        return data;
    }

    byte[] download(UUID user, UUID id, long expires, String signature) {
        links.check(user,id,expires,signature);
        return bytes(user,id);
    }

    Text text(UUID user, UUID id) { return new Text(PdfDocuments.parse(bytes(user,id),true)); }

    @Transactional
    void remove(UUID user, UUID id) {
        repository.lockOwner(user);
        var current = get(user,id);
        repository.delete(user,id,current.seriesId());
        if (current.isDefault()) repository.newest(user).ifPresent(next -> repository.setDefault(user,next));
    }
}
