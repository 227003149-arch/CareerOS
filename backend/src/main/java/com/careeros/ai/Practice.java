package com.careeros.ai;

import java.util.*;

final class Practice {
    enum Type { TECHNICAL, HR, BEHAVIORAL, JAVA, SPRING_BOOT, SQL, JAVASCRIPT, REACT }
    enum Level { BEGINNER, INTERMEDIATE, ADVANCED }
    record Card(String prompt,String explanation,String concepts) {}
    record Result(String question,String answer,int score,List<String> gaps,String expected,String feedback) {}
    record Session(String role,String subject,Type type,Level level,int count,String question,
                   List<Result> results,Integer finalScore,List<String> gaps) {}
    private Practice() {}

    // Technical questions use topic-specific reference answers. Each key contains accepted synonyms.
    static final Map<Type,List<Card>> BANK=Map.of(
        Type.JAVA,List.of(
            new Card("How do equals and hashCode interact in a HashMap?","Equal keys need the same hash. A collision still requires equality checks.","equals/equality hash/hashCode collision/collisions"),
            new Card("How would you prevent lost updates to a shared counter?","An increment is a read-modify-write operation. Use synchronization or an atomic counter.","atomic/AtomicInteger synchronized/lock thread/threads"),
            new Card("When would you use an interface over an abstract class?","An interface defines a contract. Abstract classes can share state. A class can implement multiple interfaces.","contract/interface state/fields multiple/inheritance")),
        Type.SPRING_BOOT,List.of(
            new Card("Why use constructor injection for a service?","The container supplies required dependencies. Constructor parameters allow final fields and easy replacement in tests.","dependency/dependencies constructor/final test/tests/testing"),
            new Card("What can prevent a transactional method from rolling back?","Self-invocation bypasses the proxy. Checked exceptions need explicit rollback rules by default.","proxy/self exception/exceptions rollback/transaction"),
            new Card("How would you validate a request body?","Use constraints on a DTO, trigger validation with @Valid and map validation errors to HTTP 400.","DTO/record valid/validation 400/error")),
        Type.SQL,List.of(
            new Card("When does a LEFT JOIN preserve more rows than an INNER JOIN?","A left join preserves all rows from the left, using NULL for unmatched right values. Inner joins require a match.","left NULL/nulls match/unmatched/matching"),
            new Card("How can an index help a slow query?","An index can avoid a full scan. Compare plans with EXPLAIN and account for storage and write cost.","scan/lookup explain/plan write/writes/storage"),
            new Card("Why group rows before using HAVING?","GROUP BY forms groups. WHERE filters input rows and HAVING filters aggregate results.","group where aggregate/aggregates")),
        Type.JAVASCRIPT,List.of(
            new Card("How does a closure retain access to a variable?","A returned function retains its lexical environment even after the outer function returns.","function lexical/scope variable/environment"),
            new Card("How do promises and timers interact with the event loop?","After the stack clears, promise microtasks run before the next task such as a timer.","promise/promises microtask/microtasks timer/task/setTimeout"),
            new Card("What is the difference between == and ===?","Loose equality may convert types. Strict equality requires matching types and values.","type/types coercion/convert/conversion strict")),
        Type.REACT,List.of(
            new Card("How do stable keys help React update a list?","Keys give siblings stable identity across reorders and protect local component state.","identity/id stable/unique state"),
            new Card("How should an effect manage a subscription?","Subscribe inside the effect and return cleanup. Dependencies determine when to resubscribe.","cleanup/unsubscribe dependencies/dependency effect"),
            new Card("How would you update state based on its previous value?","Pass an updater function to the setter so queued updates receive the previous value.","function/updater previous/prev queue/queued/batching")),
        Type.HR,List.of(
            new Card("Why does this role fit your goals?","Connect a specific responsibility to a past example and a development goal.","role/work example/project goal/grow/growth"),
            new Card("What strength would you bring to the team?","Name a strength, illustrate it with an example and explain the impact.","strength/skill example/project impact/result"),
            new Card("What are you currently improving?","Acknowledge a gap, describe your plan and how you measure progress.","gap/improve plan/practice measure/progress")),
        Type.BEHAVIORAL,List.of(
            new Card("Tell me about a disagreement in a team.","Describe the situation, how you listened, your decision and the outcome.","team/conflict listen/listened result/outcome"),
            new Card("Describe a mistake and how you recovered.","Own the mistake, describe the fix and the lesson applied afterward.","mistake/error fix/fixed learned/lesson"),
            new Card("Tell me about competing deadlines.","Explain the constraints, the priorities communicated to others and the outcome.","deadline/deadlines priority/priorities/prioritized result/outcome")),
        Type.TECHNICAL,List.of(
            new Card("How would you diagnose a failing feature?","Reproduce the problem, isolate the cause using logs and add a regression test.","reproduce/reproduction logs/log test/tests"),
            new Card("How would you design a reliable operation?","Describe input validation, handling errors and monitoring failures.","validate/validation error/errors monitoring/metrics"),
            new Card("How would you evaluate two implementations?","Define requirements, compare benchmark results and discuss trade-offs.","requirements/constraints benchmark/measure tradeoffs/cost"))
    );

    static String question(Type type,Level level,String role,String subject,int index) {
        String extra=switch(level) {
            case BEGINNER -> "Explain in your own words.";
            case INTERMEDIATE -> "Include a practical example.";
            case ADVANCED -> "Discuss a trade-off and a failure case.";
        };
        return role+" · "+subject+" — "+BANK.get(type).get(index).prompt()+" "+extra;
    }

    static Session answer(Session session,String answer,String feedback) {
        int position=session.results().size();
        var card=BANK.get(session.type()).get(position);
        var gaps=new ArrayList<String>();
        var terms=new HashSet<>(LocalEmbeddings.words(answer));
        var checks=new ArrayList<>(List.of(card.concepts().split(" ")));
        if (session.level()==Level.INTERMEDIATE) checks.add("example/instance/project");
        if (session.level()==Level.ADVANCED) checks.add("tradeoff/cost/risk/failure");
        for (String key:checks) {
            if (Arrays.stream(key.toLowerCase(Locale.ROOT).split("/")).noneMatch(terms::contains)) gaps.add(key.split("/")[0]);
        }
        int score=Math.round(100f*(checks.size()-gaps.size())/checks.size());
        var results=new ArrayList<>(session.results());
        results.add(new Result(session.question(),answer,score,gaps,card.explanation(),feedback));
        boolean done=results.size()==session.count();
        String next=done?null:question(session.type(),session.level(),session.role(),session.subject(),position+1);
        return new Session(session.role(),session.subject(),session.type(),session.level(),session.count(),next,results,
            done?(int)Math.round(results.stream().mapToInt(Result::score).average().orElseThrow()):null,
            results.stream().flatMap(r->r.gaps().stream()).distinct().toList());
    }
}
