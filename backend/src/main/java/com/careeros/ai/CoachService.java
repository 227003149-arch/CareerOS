package com.careeros.ai;

import com.careeros.common.*;
import com.careeros.resume.ResumeText;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import static com.careeros.ai.CoachStore.*;
import static com.careeros.ai.CoachStore.Kind.*;
import static com.careeros.ai.CoachController.*;
import static com.careeros.common.Workspace.invalid;

@Service
class CoachService {
    private final AiPolicy policy;
    private final AiRepository owners;
    private final CoachStore store;
    private final ResumeText documents;
    private final AiGateway gateway;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final CareerRetrieval retrieval;
    private final VectorRepository vectors;

    CoachService(AiPolicy policy,AiRepository owners,CoachStore store,ResumeText documents,AiGateway gateway,
                 ObjectMapper json,TransactionTemplate tx,CareerRetrieval retrieval,VectorRepository vectors) {
        this.policy=policy;
        this.owners=owners;
        this.store=store;
        this.documents=documents;
        this.gateway=gateway;
        this.json=json;
        this.tx=tx;
        this.retrieval=retrieval;
        this.vectors=vectors;
    }

    @Transactional(readOnly=true)
    PageResult<Head> list(UUID user,Kind kind,int page) { return store.list(user,kind,page); }
    @Transactional(readOnly=true)
    Entry detail(UUID user,Kind kind,UUID id) { return store.get(user,kind,id); }
    @Transactional
    void delete(UUID user,Kind kind,UUID id) { store.delete(user,kind,id); }

    private Entry save(UUID user,UUID grant,Kind kind,UUID version,String title,Entry old,Object body) {
        return tx.execute(status->{
            owners.lock(user);
            if (!policy.grant(user).equals(grant)) throw AiPolicy.denied();
            return store.save(user,grant,kind,version,Evidence.clip(title,240),old,body);
        });
    }

    private Entry current(UUID user,Kind kind,UUID id,int revision) {
        var record=store.get(user,kind,id);
        if (record.revision()!=revision) throw new ResponseStatusException(CONFLICT,"Reload this record before continuing.");
        return record;
    }

    private List<String> skills(UUID user) {
        return store.skills(user).stream().filter(s->!s.isBlank()).map(s->SafeText.clean(s,2000)).toList();
    }

    record Report(UUID resumeId,String jobExcerpt,Evidence.Review review,Evidence.Match match,List<String> tracked,String guidance) {}

    Entry analyze(UUID user,Kind kind,Analysis input) {
        if (kind!=REVIEW && kind!=ATS && kind!=GAPS) throw invalid("Select an analysis type.");
        UUID grant=policy.grant(user);
        String text=SafeText.clean(documents.read(user,input.resumeId()),32768);
        String job=kind==REVIEW?"":SafeText.clean(input.job(),6000);
        var tracked=kind==GAPS?skills(user):List.<String>of();
        var review=Evidence.review(text);
        var match=kind==REVIEW?null:Evidence.compare(text,job,String.join(" ",tracked));
        String task=switch(kind) {
            case REVIEW -> "Summarize this resume excerpt and suggest one clarity improvement. Attribute statements to the text.";
            case ATS -> "Suggest a truthful edit for this job. Never recommend adding a skill without evidence.";
            default -> "Recommend a first learning exercise using only the uncovered job terms. If none, suggest a way to show an existing skill.";
        };
        String context="Resume excerpt: "+Evidence.clip(text,850);
        if (match!=null) context+=" Job terms: "+match.mentioned()+" Matches: "+match.matched()+" Uncovered: "+match.missing()
            +" Job excerpt: "+Evidence.clip(job,500);
        String guidance=gateway.advice(user,grant,task,context,SafeText.bytes(text+job+String.join(" ",tracked)));
        String title=kind==REVIEW?"Résumé · "+Evidence.clip(text,65):Evidence.clip(job,90);
        return save(user,grant,kind,input.resumeId(),title,null,new Report(input.resumeId(),Evidence.clip(job,1000),review,match,tracked,guidance));
    }

    Entry start(UUID user,Start input) {
        UUID grant=policy.grant(user);
        String role=SafeText.clean(input.role(),300), subject=SafeText.clean(input.subject(),300);
        String question=Practice.question(input.type(),input.level(),role,subject,0);
        String scenario=gateway.advice(user,grant,
            "Write a single short interview scenario question to apply the provided concept in the named role. End with a question mark. Do not give an answer.",
            question,SafeText.bytes(question));
        if (!scenario.isBlank()) question+="\n"+scenario;
        var session=new Practice.Session(role,subject,input.type(),input.level(),input.count(),question,List.of(),null,List.of());
        return save(user,grant,PRACTICE,null,role+" · "+subject,null,session);
    }

    Entry answer(UUID user,UUID id,Answer input) {
        UUID grant=policy.grant(user);
        var old=current(user,PRACTICE,id,input.revision());
        var session=json.convertValue(old.body(),Practice.Session.class);
        if (session.question()==null) throw new ResponseStatusException(CONFLICT,"This interview is complete.");
        String answer=SafeText.clean(input.answer(),4000);
        var card=Practice.BANK.get(session.type()).get(session.results().size());
        String context="Question: "+session.question()+" Reference: "+card.explanation()+" Candidate answer: "+answer;
        String feedback=gateway.advice(user,grant,
            "Compare the candidate answer with the reference. Give one precise correction and one way to practice it.",
            context,SafeText.bytes(context));
        return save(user,grant,PRACTICE,null,old.title(),old,Practice.answer(session,answer,feedback));
    }

    Entry plan(UUID user,Roadmap input) {
        var grant=policy.grant(user);
        Entry old=input.replaceId()==null?null:current(user,PLAN,input.replaceId(),input.revision());
        String role=SafeText.clean(input.role(),300), goal=SafeText.clean(input.goal(),1000);
        String experience=SafeText.clean(input.experience(),240), topics=SafeText.clean(input.topics(),1200);
        var known=skills(user);
        var steps=LearningPlan.steps(topics,known,experience,goal);
        String context="Role: "+role+" Goal: "+goal+" Experience: "+experience+" Hours per week: "+input.weeklyHours()
            +" Study topics: "+topics+" Listed skills: "+Evidence.clip(String.join(", ",known),500);
        String guidance=gateway.advice(user,grant,"Recommend a concrete first project using the selected topics, goal and available study time.",
            context,SafeText.bytes(context));
        return save(user,grant,PLAN,null,role+" · "+goal,old,
            new LearningPlan(role,experience,goal,input.weeklyHours(),known,steps,guidance));
    }

    Entry progress(UUID user,UUID id,Progress input) {
        var grant=policy.grant(user);
        var old=current(user,PLAN,id,input.revision());
        var updated=json.convertValue(old.body(),LearningPlan.class).update(input.step(),input.completed());
        return save(user,grant,PLAN,null,old.title(),old,updated);
    }

    record Turn(String question,String answer,List<CareerRetrieval.Citation> citations) {}
    record ThreadData(UUID resumeId,List<Turn> turns) {}

    Entry chat(UUID user,Message input) {
        var grant=policy.grant(user);
        if (!policy.settings(user).vectorAvailable()) throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Enable the vector profile for chat.");
        Entry old=input.threadId()==null?null:current(user,CHAT,input.threadId(),input.revision());
        var thread=old==null?new ThreadData(input.resumeId(),List.of()):json.convertValue(old.body(),ThreadData.class);
        if (thread.turns().size()>=12) throw invalid("Start a new conversation after 12 questions.");
        if (thread.resumeId()!=null && !vectors.exists(user,grant,thread.resumeId()))
            throw invalid("Index the selected résumé version before asking about it.");
        String question=SafeText.clean(input.question(),700);
        var rows=store.sources(user).stream().map(s->new Source(s.category(),SafeText.clean(s.content(),1500))).toList();
        String previous=old==null?"":thread.turns().getLast().question();
        String query=searchTerms(question);
        if (!previous.isEmpty() && (query.isBlank() || question.matches("(?i).*\\b(it|that|those|them|this)\\b.*")))
            query+=" "+searchTerms(previous);
        if (query.isBlank()) throw invalid("Include a skill, role or other searchable term.");
        var batch=new ArrayList<String>();
        batch.add(query);
        rows.forEach(s->batch.add(s.category()+" "+s.content()));
        var embeddings=gateway.embed(user,grant,"SEARCH",batch);
        var citations=retrieval.rank(user,grant,thread.resumeId(),rows,embeddings,query);
        String answer="I found no matching evidence in your available sources.";
        if (!citations.isEmpty()) {
            String facts=citations.stream().map(h->h.source()+": "+Evidence.clip(h.excerpt(),400)).collect(Collectors.joining("\n"));
            String evidence="Previous question: "+previous+"\nCurrent question: "+question+"\nSources:\n"+facts;
            String response=gateway.advice(user,grant,
                "Answer the current question by copying one relevant continuous quote from a source exactly, without its label or quotation marks. If insufficient, return INSUFFICIENT. Never quote the questions.",
                evidence,SafeText.bytes(evidence));
            answer=groundedAnswer(response,citations);
        }
        var turns=new ArrayList<>(thread.turns());
        turns.add(new Turn(question,answer,citations));
        return save(user,grant,CHAT,thread.resumeId(),old==null?question:old.title(),old,new ThreadData(thread.resumeId(),turns));
    }

    static String groundedAnswer(String response,List<CareerRetrieval.Citation> citations) {
        if (response.isBlank()) return "Matching evidence from your workspace is listed below.";
        if (response.equalsIgnoreCase("INSUFFICIENT")) return "These records may be related, but I couldn't find a direct answer.";
        // Even a schema-valid answer can invent personal details. Only show a verified span.
        for (var citation:citations) {
            if (response.length()>=3 && citation.excerpt().contains(response))
                return "From "+citation.source()+" — “"+response+"”";
        }
        return "I couldn't verify an answer. The closest passage says “"+Evidence.clip(citations.getFirst().excerpt(),400)+"”";
    }

    static String searchTerms(String question) {
        return LocalEmbeddings.words(question).stream()
            .filter(t->!Set.of("a","an","and","the","what","how","is","are","i","my","have","in","of","to","do","for",
                "please","show","me","about","which","it","that","those","them","this","can","you","tell","with").contains(t))
            .map(t->Set.of("skills","goals","roadmaps","interviews","applications").contains(t)?t.substring(0,t.length()-1):t)
            .collect(Collectors.joining(" "));
    }
}
