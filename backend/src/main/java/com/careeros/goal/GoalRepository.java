package com.careeros.goal;

import com.careeros.common.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class GoalRepository {
    record Goal(UUID id, String title, String category, String priority, LocalDate deadline, int progress) {}
    record Milestone(UUID id, UUID goalId, String title, boolean completed, int position) {}
    private final JdbcClient db;
    GoalRepository(JdbcClient db) { this.db = db; }

    PageResult<Goal> list(UUID user, Boolean completed, int page, int size) {
        String where = "from career_goals where user_id=?";
        if (completed!=null) where += completed ? " and progress=100" : " and progress<100";
        return PageResult.query(db,Goal.class,page,size,"*",where,"updated_at desc,id",user);
    }

    Goal get(UUID user, UUID id) {
        return db.sql("select * from career_goals where user_id=? and id=?")
            .params(user,id).query(Goal.class).optional().orElseThrow(Workspace::missing);
    }

    Map<UUID,List<Milestone>> steps(UUID user, List<UUID> ids) {
        return db.sql("select * from goal_milestones where user_id=:user and goal_id in (:ids) order by position")
            .param("user",user).param("ids",ids).query(Milestone.class).list().stream()
            .collect(Collectors.groupingBy(Milestone::goalId));
    }

    UUID save(UUID user, UUID id, GoalService.GoalInput g, int progress) {
        var statement = db.sql(id==null ? """
            insert into career_goals(title,category,priority,deadline,progress,user_id)
            values (?,?,?,?,?,?) returning id
            """ : """
            update career_goals set title=?,category=?,priority=?,deadline=?,progress=?,updated_at=now()
            where user_id=? and id=? returning id
            """).params(g.title().strip(),g.category().strip(),g.priority().name(),g.deadline(),progress,user);
        if (id!=null) statement.param(id);
        return statement.query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void replace(UUID user, UUID goal, List<GoalService.Step> steps) {
        db.sql("delete from goal_milestones where user_id=? and goal_id=?").params(user,goal).update();
        int position=0;
        for (var step : steps)
            db.sql("insert into goal_milestones(user_id,goal_id,title,completed,position) values (?,?,?,?,?)")
                .params(user,goal,step.title().strip(),step.completed(),position++).update();
    }

    void lock(UUID user, UUID id) {
        db.sql("select id from career_goals where user_id=? and id=? for update")
            .params(user,id).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void mark(UUID user, UUID goal, UUID step, boolean done) {
        if (db.sql("update goal_milestones set completed=? where user_id=? and goal_id=? and id=?")
            .params(done,user,goal,step).update()==0) throw Workspace.missing();
    }

    void progress(UUID user, UUID id, int progress) {
        db.sql("update career_goals set progress=?,updated_at=now() where user_id=? and id=?")
            .params(progress,user,id).update();
    }

    void delete(UUID user, UUID id) {
        if (db.sql("delete from career_goals where user_id=? and id=?").params(user,id).update()==0)
            throw Workspace.missing();
    }
}
