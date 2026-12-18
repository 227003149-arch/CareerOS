package com.careeros.application;

import com.careeros.common.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class HistoryRepository {
    record Entry(UUID id, String status, OffsetDateTime changedAt) {}
    private final JdbcClient db;
    HistoryRepository(JdbcClient db) { this.db = db; }

    void checkResume(UUID user, UUID resume) {
        db.sql("select id from resumes where user_id=? and id=? for key share")
            .params(user,resume).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void add(UUID user, UUID application, Stage status) {
        db.sql("insert into application_status_history(user_id,application_id,status) values (?,?,?)")
            .params(user,application,status.name()).update();
    }

    PageResult<Entry> list(UUID user, UUID application, int page, int size) {
        return PageResult.query(db,Entry.class,page,size,"id,status,changed_at",
            "from application_status_history where user_id=? and application_id=?","changed_at desc,id",user,application);
    }
}
