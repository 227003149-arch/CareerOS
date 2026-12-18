package com.careeros.interview;

import com.careeros.common.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import static com.careeros.interview.InterviewService.*;

@Repository
class InterviewRepository {
    private static final String FIELDS = "i.*,a.company,a.job_title";
    private static final String FROM = """
        from interviews i join job_applications a on a.id=i.application_id and a.user_id=i.user_id
        where i.user_id=?
        """;
    private final JdbcClient db;
    InterviewRepository(JdbcClient db) { this.db = db; }

    void checkApplication(UUID user, UUID application) {
        db.sql("select id from job_applications where user_id=? and id=? for key share")
            .params(user,application).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    PageResult<InterviewView> list(UUID user, OffsetDateTime from, OffsetDateTime to, UUID application,
                          boolean upcoming, int page, int size) {
        var params = new ArrayList<Object>();
        params.add(user);
        String where = FROM;
        if (from!=null) { where += " and i.starts_at>=?"; params.add(from); }
        if (to!=null) { where += " and i.starts_at<?"; params.add(to); }
        if (application!=null) { where += " and i.application_id=?"; params.add(application); }
        if (upcoming) where += " and i.status='SCHEDULED'";
        return PageResult.query(db,InterviewView.class,page,size,FIELDS,where,"i.starts_at,i.id",params.toArray());
    }

    InterviewView get(UUID user, UUID id) {
        return db.sql("select " + FIELDS + " " + FROM + " and i.id=?")
            .params(user,id).query(InterviewView.class).optional().orElseThrow(Workspace::missing);
    }

    UUID save(UUID user, UUID id, InterviewInput i) {
        var statement = db.sql(id==null ? """
            insert into interviews(application_id,starts_at,time_zone,round,type,meeting_url,status,
                preparation_notes,feedback,result,reminder_minutes,user_id)
            values (?,?,?,?,?,?,?,?,?,?,?,?) returning id
            """ : """
            update interviews set application_id=?,starts_at=?,time_zone=?,round=?,type=?,meeting_url=?,
                status=?,preparation_notes=?,feedback=?,result=?,reminder_minutes=?,updated_at=now()
            where user_id=? and id=? returning id
            """).params(i.applicationId(),i.startsAt(),i.timeZone(),i.round().strip(),i.type().strip(),i.meetingUrl(),
                i.status().name(),i.preparationNotes(),i.feedback(),i.result(),i.reminderMinutes(),user);
        if (id!=null) statement.param(id);
        return statement.query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void delete(UUID user, UUID id) {
        if (db.sql("delete from interviews where user_id=? and id=?").params(user,id).update()==0)
            throw Workspace.missing();
    }
}
