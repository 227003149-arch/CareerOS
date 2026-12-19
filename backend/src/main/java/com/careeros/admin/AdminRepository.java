package com.careeros.admin;

import com.careeros.common.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import static com.careeros.admin.AdminService.*;

@Repository
class AdminRepository {
    private final JdbcClient db;
    AdminRepository(JdbcClient db) { this.db=db; }

    Overview overview() {
        return db.sql("""
            select (select count(*) from users) as accounts,(select count(*) from job_applications) as applications,
             (select count(*) from community_content where kind='POST' and not hidden) as posts,
             (select count(*) from ai_usage) as attempts,(select coalesce(sum(size_bytes),0) from resumes) as storage_bytes,
             (select count(*) from content_reports where decision is null) as pending_reports,
             current_timestamp as database_time
            """).query(Overview.class).single();
    }

    PageResult<Member> users(String q,String status,int page) {
        return PageResult.query(db,Member.class,page,10,"id,email,role,status,created_at",
            "from users where strpos(lower(email),lower(?))>0 and (?='' or status=?)","created_at desc,id",q,status,status);
    }

    boolean change(UUID id,String current,String next) {
        return db.sql("update users set status=?,updated_at=now() where id=? and role='USER' and status=?")
            .params(next,id,current).update()==1;
    }

    void revoke(UUID id) {
        db.sql("delete from sessions where user_id=?").param(id).update();
        db.sql("delete from action_tokens where user_id=?").param(id).update();
    }

    PageResult<Complaint> reports(int page) {
        return PageResult.query(db,Complaint.class,page,10,"r.id,c.kind,c.alias,c.body,r.reason,r.created_at",
            "from content_reports r join community_content c on r.content_id=c.id where r.decision is null",
            "r.created_at,r.id");
    }

    UUID lockSubject(UUID report) {
        return db.sql("""
            select c.id from community_content c join content_reports r on r.content_id=c.id
            where r.id=? and r.decision is null for update of c
            """).param(report).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void decide(UUID report,UUID content,boolean hide) {
        if(hide) {
            db.sql("update community_content set hidden=true where id=?").param(content).update();
            db.sql("update content_reports set decision='HIDE' where content_id=? and decision is null").param(content).update();
        } else db.sql("update content_reports set decision='DISMISS' where id=?").param(report).update();
    }

    void record(UUID actor,String action,UUID target) {
        db.sql("insert into audit_logs(actor_id,action,target_id) values (?,?,?)").params(actor,action,target).update();
    }

    PageResult<Audit> history(int page) {
        return PageResult.query(db,Audit.class,page,10,"*","from audit_logs","created_at desc,id");
    }
}
