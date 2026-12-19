package com.careeros.ai;

import com.careeros.common.*;
import tools.jackson.databind.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.CONFLICT;

@Repository
class CoachStore {
    enum Kind { REVIEW, ATS, GAPS, PRACTICE, PLAN, CHAT }
    record Head(UUID id, String title, int revision, OffsetDateTime updatedAt) {}
    record Entry(UUID id, String title, int revision, JsonNode body) {}
    record Source(String category, String content) {}
    private final JdbcClient db;
    private final ObjectMapper json;

    CoachStore(JdbcClient db, ObjectMapper json) { this.db=db; this.json=json; }

    PageResult<Head> list(UUID user, Kind kind, int page) {
        return PageResult.query(db,Head.class,page,8,"id,title,revision,updated_at",
            "from coaching_records where user_id=? and kind=?","updated_at desc,id",user,kind.name());
    }

    Entry get(UUID user, Kind kind, UUID id) {
        return db.sql("select title,revision,body::text from coaching_records where user_id=? and kind=? and id=?")
            .params(user,kind.name(),id).query((r,n)->{
                try { return new Entry(id,r.getString(1),r.getInt(2),json.readTree(r.getString(3))); }
                catch (tools.jackson.core.JacksonException e) { throw new IllegalStateException("Invalid stored coaching data."); }
            }).optional().orElseThrow(Workspace::missing);
    }

    Entry save(UUID user, UUID grant, Kind kind, UUID version, String title, Entry old, Object value) {
        String body=json.valueToTree(value).toString();
        UUID id;
        if (old==null) {
            id=db.sql("""
                insert into coaching_records(user_id,grant_id,kind,resume_id,title,body)
                values (?,?,?,?,?,?::jsonb) returning id
                """).params(user,grant,kind.name(),version,title,body)
                .query(UUID.class).single();
        } else {
            id=old.id();
            int changed=db.sql("""
                update coaching_records set body=?::jsonb, title=?, revision=revision+1,updated_at=now()
                where user_id=? and grant_id=? and kind=? and id=? and revision=?
                """).params(body,title,user,grant,kind.name(),id,old.revision()).update();
            if (changed==0) throw new ResponseStatusException(CONFLICT,"This record changed. Reopen it and try again.");
        }
        return get(user,kind,id);
    }

    void delete(UUID user, Kind kind, UUID id) {
        if (db.sql("delete from coaching_records where user_id=? and kind=? and id=?")
                .params(user,kind.name(),id).update()==0) throw Workspace.missing();
    }

    List<String> skills(UUID user) {
        return db.sql("""
            select name from skills where user_id=?
            union select technical_skills from user_profiles where user_id=? and technical_skills is not null
            order by 1 limit 100
            """).params(user,user).query(String.class).list();
    }

    List<Source> sources(UUID user) {
        return db.sql("""
            with items as (
              select 'Skill' category, name || ' · ' || proficiency || ' · ' || progress || '%' as content,updated_at
                from skills where user_id=?
              union all select 'Goal',title || ' · ' || progress || '% · ' || priority,updated_at
                from career_goals where user_id=?
              union all select 'Application',company || ' · ' || job_title || ' · ' || status,updated_at
                from job_applications where user_id=?
              union all select 'Interview',a.company || ' · ' || i.round || ' · ' || coalesce(i.preparation_notes,''),i.updated_at
                from interviews i join job_applications a on a.id=i.application_id and a.user_id=i.user_id where i.user_id=?
              union all select 'Roadmap',title || ' · ' || (body->>'goal') || ' · ' ||
                (select string_agg(p->>'topic',', ') from jsonb_array_elements(body->'steps') p),updated_at
                from coaching_records where user_id=? and kind='PLAN'
            ), ranked as (select *,row_number() over(partition by category order by updated_at desc,content) as n from items)
            select category,left(content,300) from ranked where n<=8 order by n,category
            """).params(user,user,user,user,user).query((r,n)->new Source(r.getString(1),r.getString(2))).list();
    }
}
