package com.careeros.job;

import com.careeros.common.Workspace;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import static com.careeros.job.JobService.*;

@Repository
class JobRepository {
    private final JdbcClient db;
    JobRepository(JdbcClient db) { this.db=db; }

    record Listing(UUID id,String company,String title,String location,String experience,boolean remote,
                   String url,String description,boolean imported,boolean saved,UUID applicationId,boolean available) {}
    record Profile(String technicalSkills,String preferredRoles,String interests,String experience,String location) {}

    Profile profile(UUID user) {
        return db.sql("select * from user_profiles where user_id=?").param(user).query(Profile.class)
            .optional().orElse(new Profile(null,null,null,null,null));
    }

    List<String> skills(UUID user) {
        return db.sql("select name from skills where user_id=? order by name limit 100").param(user).query(String.class).list();
    }

    List<Listing> visible(UUID user) {
        return db.sql("""
            select j.*,j.user_id is not null as imported,s.job_id is not null as saved,s.application_id,
                   j.expires_at is null or j.expires_at>now() as available
            from job_listings j left join saved_jobs s on s.job_id=j.id and s.user_id=:user
            where j.user_id=:user or (j.user_id is null and (j.expires_at>now() or s.job_id is not null))
            order by j.updated_at desc,j.id
            """).param("user",user).query(Listing.class).list();
    }

    void lock(UUID user) {
        db.sql("select id from users where id=? for update").param(user).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    UUID add(UUID user,ImportJob job) {
        return db.sql("""
            insert into job_listings(user_id,company,title,location,experience,remote,url,description)
            values(?,?,?,?,?,?,?,?) returning id
            """).params(user,job.company().strip(),job.title().strip(),job.location().strip(),job.experience().strip(),
                job.remote(),job.url(),job.description().strip()).query(UUID.class).single();
    }

    void remove(UUID user,UUID id) {
        if (db.sql("delete from job_listings where user_id=? and id=?").params(user,id).update()==0) throw Workspace.missing();
    }

    void save(UUID user,UUID id,boolean on) {
        if (on) db.sql("""
            insert into saved_jobs(user_id,job_id,shared)
            select ?,id,user_id is null from job_listings where id=? and (user_id=? or user_id is null)
            on conflict do nothing
            """).params(user,id,user).update();
        else db.sql("delete from saved_jobs where user_id=? and job_id=?").params(user,id).update();
    }

    void tracked(UUID user,UUID job,UUID application) {
        db.sql("update saved_jobs set application_id=? where user_id=? and job_id=?")
            .params(application,user,job).update();
    }

    record Feed(OffsetDateTime refreshedAt,OffsetDateTime nextRequest) {}
    Feed feed() { return db.sql("select * from job_feed").query(Feed.class).single(); }
    boolean reserve() {
        return db.sql("update job_feed set next_request=now()+interval '1 hour' where next_request<=now()").update()==1;
    }
    void backoff(Instant retry) {
        db.sql("update job_feed set next_request=greatest(next_request,?)").param(retry.atOffset(ZoneOffset.UTC)).update();
    }
    void replace(List<Jobicy.Vacancy> jobs) {
        db.sql("update job_listings set expires_at=now() where user_id is null and expires_at>now()").update();
        for(var j:jobs) {
            db.sql("""
                insert into job_listings(provider_id,company,title,location,experience,remote,url,description,expires_at)
                values(?,?,?,?,?,true,?,?,least(now()+interval '1 day',cast(? as timestamptz)))
                on conflict(provider_id) do update set company=excluded.company,title=excluded.title,
                location=excluded.location,experience=excluded.experience,url=excluded.url,
                description=excluded.description,updated_at=now(),expires_at=excluded.expires_at
                """).params(j.providerId(),j.company(),j.title(),j.location(),j.experience(),j.url(),j.description(),
                    j.expiry()==null?null:j.expiry().atOffset(ZoneOffset.UTC)).update();
        }
        db.sql("""
            delete from job_listings j where j.user_id is null and expires_at<=now()
                and not exists(select 1 from saved_jobs s where s.job_id=j.id)
            """).update();
        db.sql("update job_feed set refreshed_at=now()").update();
    }
}
