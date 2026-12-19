package com.careeros.job;

import com.careeros.common.*;
import com.careeros.application.ApplicationService;
import com.careeros.ai.AiGateway;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import static com.careeros.common.Workspace.*;
import static com.careeros.job.JobRepository.*;

@Service
public class JobService {
    record ImportJob(@NotBlank @Size(max=160) String company,@NotBlank @Size(max=180) String title,
        @NotNull @Size(max=160) String location,@NotNull @Size(max=80) String experience,@NotNull Boolean remote,
        @NotBlank @Size(max=2048) String url,@NotBlank @Size(max=12000) String description) {}
    enum View { ALL,SAVED,MATCHES }
    record Search(PageResult<Matching.Result> results,Feed feed) {}
    public record Suggestion(UUID id,String title) {}
    private final JobRepository store;
    private final ApplicationService applications;
    private final Jobicy source;
    private final TransactionTemplate tx;
    private final AiGateway ai;

    JobService(JobRepository store,ApplicationService applications,Jobicy source,TransactionTemplate tx,AiGateway ai) {
        this.store=store;
        this.applications=applications;
        this.source=source;
        this.tx=tx;
        this.ai=ai;
    }

    Feed refresh() {
        if (!store.reserve()) throw new ResponseStatusException(TOO_MANY_REQUESTS,"Shared feed refresh is on cooldown. Check the next refresh time.");
        try {
            var batch=source.fetch();
            tx.executeWithoutResult(s->store.replace(batch));
            return store.feed();
        } catch (Jobicy.Unavailable e) {
            if(e.retry!=null) store.backoff(e.retry);
            throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Jobicy is unavailable. Use cached jobs or import a listing.");
        }
    }

    private static boolean matches(String field,String query) {
        if (query.length()>120) throw invalid("Shorten the filter.");
        return field.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT));
    }

    @Transactional(readOnly=true)
    Search search(UUID user,View view,String q,String role,String location,String experience,Boolean remote,int page) {
        int offset=PageResult.offset(page,10);
        var matching=new Matching(store.profile(user),store.skills(user));
        var rows=store.visible(user).stream()
            .filter(j->view==View.SAVED?j.saved():j.available())
            .filter(j->remote==null || remote==j.remote())
            .filter(j->matches(j.title(),role) && matches(j.location(),location) && matches(j.experience(),experience))
            .filter(j->matches(j.company()+" "+j.title()+" "+j.description(),q))
            .map(matching::rank);
        if (view==View.MATCHES) rows=rows.filter(r->r.score()>0 && r.job().applicationId()==null)
            .sorted(Comparator.comparingInt(Matching.Result::score).reversed());
        var all=rows.toList();
        return new Search(PageResult.of(all.stream().skip(offset).limit(10).toList(),page,10,all.size()),store.feed());
    }

    public List<Suggestion> suggestions(UUID user) {
        return search(user,View.MATCHES,"","","","",null,0).results().items().stream()
            .filter(r->r.score()>=35).limit(3)
            .map(r->new Suggestion(r.job().id(),r.job().title()+" · "+r.job().company()+(r.job().imported()?"":" via Jobicy"))).toList();
    }

    private Listing find(UUID user,UUID id) {
        return store.visible(user).stream().filter(j->j.id().equals(id)).findFirst().orElseThrow(Workspace::missing);
    }

    String explain(UUID user,UUID id) {
        var job=find(user,id);
        var result=new Matching(store.profile(user),store.skills(user)).rank(job);
        if (!job.available() || result.score()==0) throw invalid("Choose an available job with matching terms.");
        return ai.explainMatch(user,"Job title "+job.title()+" Matched terms "+String.join(", ",result.reasons()));
    }

    @Transactional
    UUID add(UUID user,ImportJob job) {
        https(job.url());
        store.lock(user);
        if (store.visible(user).stream().filter(Listing::imported).count()>=100) throw invalid("Remove an import first. Limit 100.");
        return store.add(user,job);
    }

    @Transactional
    void remove(UUID user,UUID id) { store.remove(user,id); }

    @Transactional
    void save(UUID user,UUID id,boolean on) {
        store.lock(user);
        var job=find(user,id);
        if (!on && job.applicationId()!=null) throw invalid("This saved job is linked to an application.");
        if (on && !job.available()) throw invalid("Listing unavailable.");
        if (on && !job.saved() && store.visible(user).stream().filter(Listing::saved).count()>=100)
            throw invalid("Remove a bookmark first. Limit 100.");
        store.save(user,id,on);
    }

    @Transactional
    UUID track(UUID user,UUID id) {
        store.lock(user);
        var j=find(user,id);
        if (j.applicationId()!=null) return j.applicationId();
        if (!j.saved() || !j.available()) throw invalid("Save an available job before tracking it.");
        var application=applications.track(user,j.company(),j.title(),j.description(),j.url(),j.location(),
            j.imported()?"Manual import":"Jobicy");
        store.tracked(user,id,application);
        return application;
    }
}
