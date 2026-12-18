package com.careeros.ai;

import com.careeros.common.Workspace;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AiRepository {
    record Totals(int today, int tokens, int minute) {}
    private final JdbcClient db;

    AiRepository(JdbcClient db) { this.db = db; }

    void lock(UUID user) {
        db.sql("select id from users where id=? for update").param(user).query(UUID.class)
            .optional().orElseThrow(Workspace::missing);
    }

    Optional<UUID> grant(UUID user) {
        return db.sql("select grant_id from ai_consent where user_id=?").param(user).query(UUID.class).optional();
    }

    void consent(UUID user, boolean allow) {
        db.sql(allow ? "insert into ai_consent(user_id) values (?) on conflict do nothing"
            : "delete from ai_consent where user_id=?").param(user).update();
    }

    Totals totals(UUID user) {
        return db.sql("""
            with boundary as (select date_trunc('day',statement_timestamp(),'UTC') as midnight,
                                  statement_timestamp()-interval '60 seconds' as cutoff)
            select count(*) filter(where started_at>=midnight),
                   coalesce(sum(reserved_tokens) filter(where started_at>=midnight),0),
                   count(*) filter(where started_at>=cutoff)
            from ai_usage cross join boundary where user_id=? and started_at>=least(midnight,cutoff)
            """).param(user).query((rs,n)->new Totals(rs.getInt(1),rs.getInt(2),rs.getInt(3))).single();
    }

    UUID reserve(UUID user, String operation, int tokens) {
        return db.sql("insert into ai_usage(user_id,operation,reserved_tokens) values (?,?,?) returning id")
            .params(user,operation,tokens).query(UUID.class).single();
    }

    void finish(UUID user, UUID id, String outcome) {
        db.sql("update ai_usage set outcome=? where user_id=? and id=? and outcome='PENDING'")
            .params(outcome,user,id).update();
    }
}
