package com.careeros.ai;

import java.util.*;
import static com.careeros.common.Workspace.invalid;

record LearningPlan(String role,String experience,String goal,int weeklyHours,List<String> currentSkills,
                    List<Step> steps,String guidance) {
    record Step(String phase,String topic,String milestone,int hours,String resource,boolean completed) {}

    static List<Step> steps(String topics,List<String> current,String experience,String goal) {
        var names=Arrays.stream(topics.split("[,;]")).map(String::strip).filter(s->!s.isBlank()).distinct().toList();
        if (names.isEmpty() || names.size()>8 || names.stream().anyMatch(n->n.length()>80))
            throw invalid("Supply one to eight topics of at most 80 characters each.");
        var steps=new ArrayList<Step>();
        boolean beginner=experience.matches("(?i).*(beginner|student|entry|new).*");
        for (String name:names) {
            String topic=Evidence.TERMS.stream().filter(t->t.equalsIgnoreCase(name)).findFirst().orElse(name);
            boolean known=current.stream().anyMatch(s->Evidence.contains(s,topic));
            steps.add(new Step("Explore",topic,"Explain "+topic+" in your own words and solve one exercise.",
                known?2:beginner?8:5,Evidence.resource(topic),false));
            steps.add(new Step("Apply",topic,"Build a small example using "+topic+" toward this goal: "+goal,
                beginner?10:6,Evidence.resource(topic),false));
        }
        return List.copyOf(steps);
    }

    LearningPlan update(int position,boolean done) {
        if (position<0 || position>=steps.size()) throw invalid("Choose an existing milestone.");
        var next=new ArrayList<>(steps);
        var s=steps.get(position);
        next.set(position,new Step(s.phase,s.topic,s.milestone,s.hours,s.resource,done));
        return new LearningPlan(role,experience,goal,weeklyHours,currentSkills,next,guidance);
    }
}
