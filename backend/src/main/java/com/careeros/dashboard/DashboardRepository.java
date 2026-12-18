package com.careeros.dashboard;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DashboardRepository {
    record Count(String status, long total) {}
    record Progress(long total, long completed, int averageProgress) {}
    record Interview(UUID id, UUID applicationId, String company, String jobTitle, String round,
                     OffsetDateTime startsAt, String timeZone) {}
    record Activity(String category, UUID sourceId, String title, OffsetDateTime occurredAt) {}
    record Deadline(String category, UUID sourceId, String title, LocalDate dueOn) {}
    record Day(LocalDate day, long changes) {}

    private final JdbcClient db;
    DashboardRepository(JdbcClient db) { this.db = db; }

    List<Count> counts(UUID user) {
        return db.sql("select status,count(*) as total from job_applications where user_id=? group by status")
            .param(user).query(Count.class).list();
    }

    Progress skills(UUID user) { return progress(user,"skills"); }
    Progress goals(UUID user) { return progress(user,"career_goals"); }

    private Progress progress(UUID user, String table) {
        return db.sql("""
            select count(*) as total,count(*) filter (where progress=100) as completed,
                   coalesce(round(avg(progress)),0)::integer as average_progress
            from %s where user_id=?
            """.formatted(table)).param(user).query(Progress.class).single();
    }

    List<Day> activity(UUID user, ZoneId zone, LocalDate today) {
        return db.sql("""
            select (changed_at at time zone ?)::date as day,count(*) as changes
            from application_status_history where user_id=? and changed_at>=?
            group by 1 order by 1
            """).params(zone.getId(),user,today.minusDays(29).atStartOfDay(zone).toOffsetDateTime())
            .query(Day.class).list();
    }

    List<Activity> recent(UUID user) {
        return db.sql("""
            select * from workspace_activity where user_id=?
            order by occurred_at desc,category,source_id limit 10
            """).param(user).query(Activity.class).list();
    }

    List<Deadline> deadlines(UUID user, LocalDate today) {
        return db.sql("""
            select * from workspace_deadlines where user_id=? and due_on>=?
            order by due_on,category,source_id limit 10
            """).params(user,today).query(Deadline.class).list();
    }

    long upcomingCount(UUID user) {
        return db.sql("""
            select count(*) from interviews where user_id=? and status='SCHEDULED' and starts_at>=now()
            """).param(user).query(Long.class).single();
    }

    List<Interview> upcoming(UUID user) {
        return db.sql("""
            select i.id,i.application_id,a.company,a.job_title,i.round,i.starts_at,i.time_zone
            from interviews i join job_applications a on a.user_id=i.user_id and a.id=i.application_id
            where i.user_id=? and i.status='SCHEDULED' and i.starts_at>=now()
            order by i.starts_at,i.id limit 10
            """).param(user).query(Interview.class).list();
    }
}
