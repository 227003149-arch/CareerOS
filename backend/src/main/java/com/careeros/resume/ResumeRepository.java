package com.careeros.resume;

import com.careeros.common.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import static com.careeros.resume.ResumeService.*;

@Repository
class ResumeRepository {
    private static final String FIELDS = "id,series_id,version,name,is_default,size_bytes,created_at";
    private final JdbcClient db;
    ResumeRepository(JdbcClient db) { this.db = db; }

    void lockOwner(UUID user) {
        db.sql("select id from users where id=? for update").param(user)
            .query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    PageResult<ResumeView> list(UUID user, UUID series, int page, int size) {
        return PageResult.query(db,ResumeView.class,page,size,FIELDS,
            "from resumes where user_id=?" + (series==null ? "" : " and series_id=?"),
            series==null ? "created_at desc,id" : "version desc",
            series==null ? new Object[]{user} : new Object[]{user,series});
    }

    long usage(UUID user) {
        return db.sql("select coalesce(sum(size_bytes),0) from resumes where user_id=?")
            .param(user).query(Long.class).single();
    }

    ResumeView get(UUID user, UUID id) {
        return db.sql("select "+FIELDS+" from resumes where user_id=? and id=?")
            .params(user,id).query(ResumeView.class).optional().orElseThrow(Workspace::missing);
    }

    String checksum(UUID user, UUID id) {
        return db.sql("select sha256 from resumes where user_id=? and id=?")
            .params(user,id).query(String.class).optional().orElseThrow(Workspace::missing);
    }

    record Version(UUID id, int lastVersion) {}

    Version next(UUID user, UUID series) {
        if (series==null) return db.sql("insert into resume_series(user_id) values (?) returning id,last_version")
            .param(user).query(Version.class).single();
        return db.sql("""
            update resume_series set last_version=last_version+1
            where user_id=? and id=? returning id,last_version
            """).params(user,series).query(Version.class).optional().orElseThrow(Workspace::missing);
    }

    void add(UUID user, UUID id, Version series, String name, int length, String checksum, boolean primary) {
        db.sql("""
            insert into resumes(id,user_id,series_id,version,name,size_bytes,sha256,is_default)
            values (?,?,?,?,?,?,?,?)
            """).params(id,user,series.id(),series.lastVersion(),name,length,checksum,primary).update();
    }

    void clearDefault(UUID user) {
        db.sql("update resumes set is_default=false where user_id=? and is_default").param(user).update();
    }

    void setDefault(UUID user, UUID id) {
        db.sql("update resumes set is_default=true where user_id=? and id=?").params(user,id).update();
    }

    void rename(UUID user, UUID id, String name) {
        if (db.sql("update resumes set name=? where user_id=? and id=?").params(name,user,id).update()==0)
            throw Workspace.missing();
    }

    void delete(UUID user, UUID id, UUID series) {
        db.sql("delete from resumes where user_id=? and id=?").params(user,id).update();
        db.sql("""
            delete from resume_series s where s.user_id=? and s.id=?
            and not exists (select 1 from resumes r where r.series_id=s.id and r.user_id=s.user_id)
            """).params(user,series).update();
    }

    Optional<UUID> newest(UUID user) {
        return db.sql("select id from resumes where user_id=? order by created_at desc,id limit 1")
            .param(user).query(UUID.class).optional();
    }
}
