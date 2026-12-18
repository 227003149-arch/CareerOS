package com.careeros.ai;

import com.careeros.resume.ResumeText;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
class ResumeIndex {
    record Indexed(UUID version, int chunks, String model) {}
    private final AiPolicy policy;
    private final AiRepository owners;
    private final ResumeText documents;
    private final AiGateway gateway;
    private final VectorRepository vectors;
    private final TransactionTemplate transactions;
    private final boolean enabled;

    ResumeIndex(AiPolicy policy, AiRepository owners, ResumeText documents, AiGateway gateway,
                VectorRepository vectors, TransactionTemplate transactions,
                @Value("${careeros.ai.vector:false}") boolean enabled) {
        this.policy=policy;
        this.owners=owners;
        this.documents=documents;
        this.gateway=gateway;
        this.vectors=vectors;
        this.transactions=transactions;
        this.enabled=enabled;
    }

    private void requireVector() {
        if (!enabled) throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Local vector storage is not configured.");
    }

    Indexed index(UUID user, UUID version) {
        var grant=policy.grant(user);
        requireVector();
        var parts=SafeText.chunks(SafeText.clean(documents.read(user,version),32768));
        var embeddings=gateway.embed(user,grant,"INDEX",parts);
        transactions.executeWithoutResult(status->{
            owners.lock(user);
            if (!grant.equals(policy.grant(user))) throw AiPolicy.denied();
            vectors.replace(user,grant,version,parts,embeddings);
        });
        return new Indexed(version,parts.size(),LocalEmbeddings.MODEL);
    }

    List<VectorRepository.Hit> search(UUID user, UUID version, String raw) {
        var grant=policy.grant(user);
        requireVector();
        if (!vectors.exists(user,grant,version)) throw com.careeros.common.Workspace.missing();
        var query=SafeText.clean(raw,512);
        var vector=gateway.embed(user,grant,"SEARCH",List.of(query)).getFirst();
        var terms=new HashSet<>(LocalEmbeddings.words(query));
        return vectors.nearest(user,grant,version,vector).stream()
            .filter(hit->hit.similarity()>0 && !Collections.disjoint(terms,LocalEmbeddings.words(hit.excerpt())))
            .toList();
    }

    @org.springframework.transaction.annotation.Transactional
    void remove(UUID user, UUID version) {
        requireVector();
        owners.lock(user);
        if (vectors.delete(user,version)==0) throw com.careeros.common.Workspace.missing();
    }
}
