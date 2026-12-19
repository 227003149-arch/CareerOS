package com.careeros.admin;

import com.careeros.common.*;
import java.util.*;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.CONFLICT;

@Service
@org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
@Transactional
class AdminService {
    record Overview(long accounts,long applications,long posts,long attempts,long storageBytes,long pendingReports,
                    OffsetDateTime databaseTime) {}
    record Member(UUID id,String email,String role,String status,OffsetDateTime createdAt) {}
    record Complaint(UUID id,String kind,String alias,String body,String reason,OffsetDateTime createdAt) {}
    record Audit(UUID id,UUID actorId,String action,UUID targetId,OffsetDateTime createdAt) {}
    enum Decision { DISMISS,HIDE }
    enum Status { ACTIVE,DISABLED }
    private final AdminRepository store;
    AdminService(AdminRepository store) { this.store=store; }

    Overview overview() { return store.overview(); }
    PageResult<Member> users(String q,String status,int page) {
        if (q.length()>254 || !Set.of("","ACTIVE","PENDING","DISABLED").contains(status))
            throw Workspace.invalid("Check the search filters.");
        return store.users(q.strip(),status,page);
    }
    PageResult<Complaint> reports(int page) { return store.reports(page); }
    PageResult<Audit> history(int page) { return store.history(page); }

    void change(UUID actor,UUID id,Status status) {
        String current=status==Status.ACTIVE?"DISABLED":"ACTIVE";
        if (actor.equals(id) || !store.change(id,current,status.name()))
            throw new ResponseStatusException(CONFLICT,"Only other verified regular accounts can change state.");
        store.revoke(id);
        store.record(actor,status.name(),id);
    }

    void resolve(UUID actor,UUID id,Decision decision) {
        var content=store.lockSubject(id);
        store.decide(id,content,decision==Decision.HIDE);
        store.record(actor,decision.name(),content);
    }
}
