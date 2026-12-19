package com.careeros.notification;

import com.careeros.common.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import static com.careeros.notification.NotificationService.*;

@Repository
class NotificationRepository {
    private final JdbcClient db;
    NotificationRepository(JdbcClient db) { this.db = db; }

    void lock(UUID user) {
        db.sql("select id from users where id=? for update").param(user)
            .query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    Optional<Preferences> preferences(UUID user) {
        return db.sql("select * from notification_preferences where user_id=?")
            .param(user).query(Preferences.class).optional();
    }

    void save(UUID user, Preferences p) {
        db.sql("""
            insert into notification_preferences(user_id,time_zone,interviews,applications,goals,learning,account_events,recommendations,community)
            values (?,?,?,?,?,?,?,?,?) on conflict (user_id) do update set
            time_zone=excluded.time_zone, interviews=excluded.interviews, applications=excluded.applications,
            goals=excluded.goals, learning=excluded.learning, account_events=excluded.account_events,
            recommendations=excluded.recommendations, community=excluded.community
            """).params(user,p.timeZone(),p.interviews(),p.applications(),p.goals(),p.learning(),p.accountEvents(),p.recommendations(),p.community()).update();
    }

    void account(UUID user, String message) {
        db.sql("""
            insert into notifications(user_id,category,source_id,message,event_key)
            values (?,'ACCOUNT',?,?,?)
            """).params(user,user,message,"ACCOUNT:"+UUID.randomUUID()).update();
    }

    void reconcile(UUID user, Preferences p, LocalDate today) {
        // A stable event key preserves read state. A moved deadline or interview gets a new key.
        db.sql("""
            with due(category,source_id,message,event_key) as materialized (
                select d.category,d.source_id,d.title || ' due ' || d.due_on,
                       d.category || ':' || d.source_id || ':' || d.due_on
                from workspace_deadlines d
                where d.user_id=:owner and d.due_on between :today and cast(:today as date)+7
                  and ((d.category='APPLICATION' and :apps) or (d.category='GOAL' and :goals)
                       or (d.category='LEARNING' and :learning))
                union all
                select 'INTERVIEW',i.id,'Upcoming ' || i.round || ' interview with ' || a.company,
                       'INTERVIEW:' || i.id || ':' || extract(epoch from i.starts_at)
                from interviews i join job_applications a on a.user_id=i.user_id and a.id=i.application_id
                where i.user_id=:owner and :interviews and i.status='SCHEDULED'
                  and i.starts_at>=now() and i.starts_at<=now()+i.reminder_minutes*interval '1 minute'
                union all
                select 'LEARNING',s.id,'Completed ' || s.name,'COMPLETED:' || s.id
                from skills s where s.user_id=:owner and :learning and s.progress=100
                union all
                select 'COMMUNITY',p.id,'New reply to your community post','REPLY:' || c.id
                from community_content p join community_content c on c.parent_id=p.id
                join users u on u.id=c.user_id and u.status='ACTIVE'
                where :social and p.user_id=:owner and not p.hidden and not c.hidden and c.user_id<>:owner
                union all
                select 'COMMUNITY',p.id,'Your community post received a like','LIKE:' || p.id
                from community_content p where :social and p.user_id=:owner and not p.hidden
                    and exists(select 1 from community_likes l join users u on u.id=l.user_id
                        where u.status='ACTIVE' and l.content_id=p.id and l.user_id<>:owner)
            ), removed as (
                delete from notifications n where n.user_id=:owner and n.category not in ('ACCOUNT','RECOMMENDATION')
                  and not exists(select 1 from due where due.event_key=n.event_key)
            )
            insert into notifications(user_id,category,source_id,message,event_key)
            select :owner,category,source_id,message,event_key from due
            on conflict (user_id,event_key) do update set message=excluded.message
                where notifications.message<>excluded.message
            """).param("owner",user).param("today",today).param("apps",p.applications())
            .param("goals",p.goals()).param("learning",p.learning()).param("interviews",p.interviews()).param("social",p.community()).update();
    }

    void recommend(UUID user,List<com.careeros.job.JobService.Suggestion> jobs) {
        var current=jobs.stream().map(com.careeros.job.JobService.Suggestion::id).toList();
        var previous=db.sql("select source_id from notifications where user_id=? and category='RECOMMENDATION'")
            .param(user).query(UUID.class).list();
        for (var id:previous) if (!current.contains(id))
            db.sql("delete from notifications where user_id=? and category='RECOMMENDATION' and source_id=?")
                .params(user,id).update();
        for (var job:jobs)
            db.sql("""
                insert into notifications(user_id,category,source_id,message,event_key)
                values (?,'RECOMMENDATION',?,?,?) on conflict(user_id,event_key) do update set message=excluded.message
                where notifications.message<>excluded.message
                """).params(user,job.id(),"Job match · "+job.title(),"JOB:"+job.id()).update();
    }

    long unread(UUID user) {
        return db.sql("select count(*) from notifications where user_id=? and read_at is null")
            .param(user).query(Long.class).single();
    }

    PageResult<Notice> list(UUID user, boolean unread, int page, int size) {
        return PageResult.query(db,Notice.class,page,size,"*",
            "from notifications where user_id=?"+(unread ? " and read_at is null" : ""),
            "created_at desc,id",user);
    }

    void mark(UUID user, UUID id, boolean read) {
        if (db.sql("""
            update notifications set read_at=case when ? then coalesce(read_at,now()) else null end
            where user_id=? and id=?
            """).params(read,user,id).update()==0) throw Workspace.missing();
    }

    void readAll(UUID user) {
        db.sql("update notifications set read_at=now() where user_id=? and read_at is null").param(user).update();
    }
}
