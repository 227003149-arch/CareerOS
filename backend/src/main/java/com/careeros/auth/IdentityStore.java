package com.careeros.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class IdentityStore {
    record Account(UUID id, String email, String passwordHash, String role, String status) {}
    record Action(UUID userId, String newEmail) {}
    record Session(UUID id, UUID userId, boolean used) {}
    private final JdbcClient db;

    public IdentityStore(JdbcClient db) { this.db = db; }

    Optional<Account> byEmail(String email) {
        return db.sql("select * from users where lower(email)=lower(?)")
            .param(email).query(Account.class).optional();
    }

    Optional<Account> lock(UUID id) {
        return db.sql("select * from users where id=? for update").param(id).query(Account.class).optional();
    }

    Optional<UUID> register(String email, String hash, String name) {
        var id = db.sql("insert into users(email,password_hash) values (?,?) on conflict do nothing returning id")
            .params(email, hash).query(UUID.class).optional();
        id.ifPresent(key -> db.sql("insert into user_profiles(user_id,full_name) values (?,?)").params(key,name).update());
        return id;
    }

    void issue(UUID id, String purpose, String digest, String email) {
        db.sql("""
            insert into action_tokens (user_id,purpose,digest,new_email,expires_at)
            values (?,?,?,?,now()+interval '20 minutes')
            on conflict (user_id,purpose) do update set digest=excluded.digest,
            new_email=excluded.new_email,expires_at=excluded.expires_at
            """).params(id,purpose,digest,email).update();
    }

    Optional<UUID> actionOwner(String digest, String purpose) {
        return db.sql("select user_id from action_tokens where digest=? and purpose=? and expires_at>now()")
            .params(digest,purpose).query(UUID.class).optional();
    }

    Action consume(String digest) {
        return db.sql("delete from action_tokens where digest=? and expires_at>now() returning user_id,new_email")
            .param(digest).query(Action.class).optional().orElseThrow(IdentityService::invalid);
    }

    void activate(UUID id) {
        db.sql("update users set status='ACTIVE',updated_at=now() where id=?").param(id).update();
    }

    void email(UUID id, String email) {
        db.sql("update users set email=?,updated_at=now() where id=?").params(email,id).update();
        invalidate(id);
    }

    void password(UUID id, String hash) {
        db.sql("update users set password_hash=?,updated_at=now() where id=?").params(hash,id).update();
        invalidate(id);
    }

    private void invalidate(UUID id) {
        db.sql("delete from sessions where user_id=?").param(id).update();
        db.sql("delete from action_tokens where user_id=?").param(id).update();
    }

    void delete(UUID id) {
        db.sql("delete from users where id=?").param(id).update();
    }

    UUID start(UUID userId) {
        UUID id = UUID.randomUUID();
        db.sql("delete from sessions where user_id=? and expires_at<=now()").param(userId).update();
        db.sql("insert into sessions values (?,?,now()+interval '7 days')").params(id,userId).update();
        return id;
    }

    void addRefresh(String digest, UUID session) {
        db.sql("insert into refresh_tokens(digest,session_id) values (?,?)").params(digest,session).update();
    }

    Optional<Session> session(String digest) {
        return db.sql("""
            select s.id,s.user_id,r.used from sessions s join refresh_tokens r on s.id=r.session_id
            where r.digest=? and s.expires_at>now()
            """).param(digest).query(Session.class).optional();
    }

    boolean rotate(String digest) {
        return db.sql("update refresh_tokens set used=true where digest=? and not used").param(digest).update()==1;
    }

    void end(UUID session) {
        db.sql("delete from sessions where id=?").param(session).update();
    }

    public boolean live(UUID session, UUID user, String role) {
        return db.sql("""
            select exists(select 1 from sessions s join users u on u.id=s.user_id
            where s.id=? and u.id=? and u.role=? and u.status='ACTIVE' and s.expires_at>now())
            """).params(session,user,role).query(Boolean.class).single();
    }
}
