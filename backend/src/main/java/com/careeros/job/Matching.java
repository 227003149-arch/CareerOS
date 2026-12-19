package com.careeros.job;

import java.util.*;
import java.util.regex.Pattern;
import static com.careeros.job.JobRepository.*;

final class Matching {
    record Result(Listing job,int score,List<String> reasons) {}
    private record Signal(String label,int weight,List<Pattern> terms) {}
    private final List<Signal> signals;

    Matching(Profile p,List<String> skills) {
        signals=List.of(signal("Skills",35,p.technicalSkills(),skills),signal("Preferred role",25,p.preferredRoles(),List.of()),
            signal("Interests",15,p.interests(),List.of()),signal("Experience",15,p.experience(),List.of()),
            signal("Location",10,p.location(),List.of()));
    }

    private Signal signal(String label,int weight,String text,List<String> extra) {
        var terms=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        terms.addAll(extra);
        if(text!=null) terms.addAll(Arrays.asList(text.split("[,;\\n]")));
        return new Signal(label,weight,terms.stream().map(String::strip).filter(t->!t.isEmpty()).map(t->
            Pattern.compile("(?iu)(?<![\\p{L}\\p{N}+#])"+Pattern.quote(t)+"(?![\\p{L}\\p{N}+#])")).toList());
    }

    Result rank(Listing j) {
        String full=j.title()+" "+j.description();
        var reasons=new ArrayList<String>();
        int score=0;
        for(var signal:signals) {
            String evidence=switch(signal.label()) {
                case "Preferred role" -> j.title();
                case "Location" -> j.location()+(j.remote()?" Remote":"");
                case "Experience" -> j.experience()+" "+j.title();
                default -> full;
            };
            var hits=signal.terms().stream().map(p->p.matcher(evidence)).filter(m->m.find())
                .map(m->m.group()).distinct().limit(5).toList();
            if (!hits.isEmpty()) {
                reasons.add(signal.label()+" +"+signal.weight()+" · "+String.join(", ",hits));
                score+=signal.weight();
            }
        }
        return new Result(j,score,reasons);
    }
}
