package com.careeros.user;

import java.util.*;
import java.net.URI;
import java.io.*;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@Transactional
class ProfileService {
    record Account(UUID id,String email,String role,Profile profile) {}
    private final ProfileRepository repository;
    private final WorkspaceExport workspace;
    ProfileService(ProfileRepository repository, WorkspaceExport workspace) {
        this.repository=repository;
        this.workspace=workspace;
    }

    record Export(UUID id, String email, String role, Profile profile, Map<String,List<Map<String,Object>>> workspace) {}

    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Export export(UUID id) {
        var account = read(id);
        return new Export(id,account.email(),account.role(),account.profile(),workspace.rows(id));
    }

    Account read(UUID id) { return repository.read(id); }

    Account save(UUID id,Profile profile) {
        for (String link : new String[]{profile.github(),profile.linkedin(),profile.portfolio()}) {
            if (link==null || link.isBlank()) continue;
            try {
                var uri=URI.create(link);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null)
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(BAD_REQUEST,"Use valid HTTPS profile links.");
            }
        }
        repository.save(id,profile,picture(profile.picture()));
        return read(id);
    }

    private String picture(String value) {
        if (value==null || value.isEmpty()) return null;
        try {
            byte[] data=Base64.getDecoder().decode(value);
            try (var stream=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
                var reader=ImageIO.getImageReadersByFormatName("png").next();
                try {
                    reader.setInput(stream);
                    if (reader.getWidth(0)>256 || reader.getHeight(0)>256) throw new IOException();
                    var image=reader.read(0);
                    var output=new ByteArrayOutputStream();
                    ImageIO.write(image,"png",output);
                    String encoded=Base64.getEncoder().encodeToString(output.toByteArray());
                    if (encoded.length()>180000) throw new IOException();
                    return encoded;
                } finally { reader.dispose(); }
            }
        } catch (IOException | RuntimeException e) {
            throw new ResponseStatusException(BAD_REQUEST,"Choose a smaller PNG profile photo.");
        }
    }
}
