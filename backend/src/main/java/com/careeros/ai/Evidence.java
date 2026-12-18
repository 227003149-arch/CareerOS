package com.careeros.ai;

import java.util.*;
import java.util.regex.Pattern;

/** Match complete named terms rather than silently inferring job requirements. */
final class Evidence {
    private Evidence() {}
    static final List<String> TERMS=List.of(("Java|Spring Boot|SQL|JavaScript|React|Python|Git|Docker|HTML|CSS|TypeScript|"
        +"Node.js|PostgreSQL|MySQL|MongoDB|Redis|C++|C#|.NET|Go|Rust|Kotlin|Angular|Vue|REST|GraphQL|AWS|Azure|"
        +"Kubernetes|Linux|Terraform|CI/CD|JUnit|Kafka|Excel|Power BI|Tableau|Pandas|Machine learning|Data analysis|"
        +"Communication|Leadership|Teamwork|Project management|Figma|Sales|Customer service|Marketing|Testing|Agile").split("\\|"));
    static final Set<String> STOP=Set.of(("this that from with have will must need your skills required experience work "
        +"years year role looking position team candidate preferred strong ability should using about responsibilities "
        +"into their including relevant working knowledge only plus requirements").split(" "));
    static final List<String> LINKS=List.of(
        "https://dev.java/learn/", "https://spring.io/guides/", "https://www.postgresql.org/docs/current/tutorial.html",
        "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Guide","https://react.dev/learn/",
        "https://docs.python.org/3/tutorial/","https://git-scm.com/book/en/v2","https://docs.docker.com/get-started/");

    static String resource(String topic) {
        int i=TERMS.indexOf(topic);
        return i>=0 && i<LINKS.size() ? LINKS.get(i) : "https://learn.microsoft.com/en-us/training/";
    }

    static boolean contains(String text,String term) {
        return Pattern.compile("(?iu)(?<![\\p{L}\\p{N}+#])"+Pattern.quote(term)+"(?![\\p{L}\\p{N}+#])")
            .matcher(text).find();
    }

    static List<String> skills(String text) {
        return TERMS.stream().filter(term->contains(text,term)).toList();
    }

    static List<String> keywords(String job) {
        return LocalEmbeddings.words(job).stream().filter(t->t.length()>=4 && !STOP.contains(t)
            && t.chars().anyMatch(Character::isLetter)).distinct().limit(30).toList();
    }

    static String clip(String text,int max) {
        if (text.length()<=max) return text;
        int end=Character.isLowSurrogate(text.charAt(max))?max-1:max;
        return text.substring(0,end)+"…";
    }

    record Review(String excerpt, List<String> skills, List<String> strengths, List<String> weaknesses,
                  List<String> missingSections, String formatting, String clarity, String action) {}

    static Review review(String text) {
        var found=skills(text);
        var absent=List.of("Experience","Education","Skills","Projects").stream()
            .filter(s->!contains(text,s)).toList();
        var plus=new ArrayList<String>();
        var minus=new ArrayList<String>();
        if (text.matches("(?s).*\\d+(?:\\.\\d+)?%.*")) plus.add("A percentage gives a reader a measurable detail to inspect.");
        else minus.add("Check whether you can support an outcome with a real measurement.");
        if (found.isEmpty()) minus.add("No tools or skills from the local vocabulary were detected.");
        else plus.add("Named skills are visible in the extracted text.");
        if (absent.size()<3) plus.add("Several conventional section labels are present.");
        if (text.length()<300) minus.add("Very little text was extracted. Check whether this PDF has selectable text.");
        String clarity=Pattern.compile("(?i)responsible for|helped with|worked on").matcher(text).find()
            ? "Replace vague phrases such as “worked on” with the specific action you took."
            : "Use parallel verbs, consistent tense and short sentences. Check grammar in the original PDF.";
        return new Review(clip(text,500),found,plus,minus,absent,
            "Text extraction cannot assess fonts or spacing. Check reading order, headings and bullet alignment in the PDF.",
            clarity,"Pick one project and describe your contribution, method and verifiable result.");
    }

    record Priority(String topic,String difficulty,String action,String resource) {}
    record Match(List<String> mentioned,List<String> explicitlyRequired,List<String> matched,List<String> missing,
                 List<String> keywords,List<String> covered,int score,String experience,List<Priority> priorities) {}

    static Match compare(String text,String job,String tracked) {
        var terms=skills(job);
        var required=terms.stream().filter(t->Arrays.stream(job.split("[.;\\n]"))
            .anyMatch(s->contains(s,t) && s.matches("(?i).*(?:required|must have|mandatory|requires).*")
                && !s.matches("(?i).*(?:preferred|optional|not required|nice to have).*"))).toList();
        String combined=text+" "+tracked;
        var yes=terms.stream().filter(t->contains(combined,t)).toList();
        var no=terms.stream().filter(t->!yes.contains(t)).sorted(Comparator.comparing(t->!required.contains(t))).toList();
        var keys=keywords(job);
        var covered=keys.stream().filter(t->contains(text,t)).toList();
        if (terms.isEmpty() && keys.isEmpty()) throw com.careeros.common.Workspace.invalid("Add more detail to the job description.");
        double skillWeight=terms.isEmpty()?0:keys.isEmpty()?1:.7;
        int score=(int)Math.round(100*(skillWeight*yes.size()/Math.max(1,terms.size())+
            (1-skillWeight)*covered.size()/Math.max(1,keys.size())));
        String experience=Arrays.stream(text.split("(?<=[.!?])\\s+"))
            .filter(s->yes.stream().anyMatch(t->contains(s,t))).findFirst().map(s->clip(s,360))
            .orElse("No résumé sentence containing a matched skill was found.");
        var priorities=no.stream().map(t->new Priority(t,Set.of("Kubernetes","Machine learning","Kafka","Terraform").contains(t)
            ?"Advanced":Set.of("Git","HTML","CSS","Excel").contains(t)?"Introductory":"Intermediate",
            "Study "+t+", complete one small exercise and record what you can demonstrate.",resource(t))).toList();
        return new Match(terms,required,yes,no,keys,covered,score,experience,priorities);
    }
}
