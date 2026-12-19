package com.careeros.community;

import com.careeros.common.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import static com.careeros.community.CommunityService.*;

@Repository
class CommunityRepository {
    private final JdbcClient db;
    CommunityRepository(JdbcClient db) { this.db=db; }

    private static final String VISIBLE="""
        not c.hidden and exists(select 1 from users u where u.id=c.user_id and u.status='ACTIVE')
        and (c.parent_id is null or exists(select 1 from community_content p join users a on p.user_id=a.id
             where p.id=c.parent_id and not p.hidden and a.status='ACTIVE'))
        """;

    Card profile(UUID id) {
        return db.sql("select id,alias,body from community_content c where kind='PROFILE' and id=? and "+VISIBLE)
            .param(id).query(Card.class).optional().orElseThrow(Workspace::missing);
    }

    Optional<Card> mine(UUID user) {
        return db.sql("select id,alias,body from community_content where user_id=? and kind='PROFILE'")
            .param(user).query(Card.class).optional();
    }

    PageResult<Item> list(UUID user,String kind,UUID parent,String term,int page,boolean mine) {
        String from="""
            from (select cast(? as uuid) as viewer) v cross join community_content c
            left join community_content a on c.user_id=a.user_id and a.kind='PROFILE' and not a.hidden
            where strpos(lower(c.body || ' ' || coalesce(a.alias,'')), lower(?))>0 and
            """;
        var params=new ArrayList<Object>(List.of(user,term));
        if (mine) from+=" c.user_id=v.viewer ";
        else {
            from+=VISIBLE+" and c.kind=? ";
            params.add(kind);
            if(parent!=null) { from+=" and c.parent_id=? "; params.add(parent); }
        }
        return PageResult.query(db,Item.class,page,10,"""
            c.id,c.kind,c.body,c.created_at,c.user_id=v.viewer as mine,c.hidden,a.alias,a.id as profile_id,
            (select count(*) from community_likes l join users u on u.id=l.user_id
               where l.content_id=c.id and u.status='ACTIVE') as likes,
            exists(select 1 from community_likes l where l.content_id=c.id and l.user_id=v.viewer) as liked,
            (select count(*) from community_content r join users u on u.id=r.user_id
               where r.parent_id=c.id and not r.hidden and u.status='ACTIVE') as replies
            """,from,"c.created_at desc,c.id",params.toArray());
    }

    boolean reserve(UUID user) {
        return db.sql("""
            insert into community_limit(user_id) values (?) on conflict(user_id) do update set
              attempts=case when community_limit.started_at<=now()-interval '1 minute' then 1 else community_limit.attempts+1 end,
              started_at=case when community_limit.started_at<=now()-interval '1 minute' then now() else community_limit.started_at end
              where community_limit.attempts<12 or community_limit.started_at<=now()-interval '1 minute'
            """).param(user).update()==1;
    }

    void visible(UUID id,boolean post) {
        db.sql("select c.id from community_content c where c.id=? and "+VISIBLE+
            (post?" and c.kind='POST'":"")+" for share of c")
            .param(id).query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    boolean duplicate(UUID user,String text) {
        return db.sql("""
            select exists(select 1 from community_content where user_id=? and lower(body)=lower(?)
                and created_at>now()-interval '10 minutes')
            """).params(user,text).query(Boolean.class).single();
    }

    UUID publish(UUID user,String kind,UUID parent,String alias,String text) {
        return db.sql("insert into community_content(user_id,kind,parent_id,alias,body) values (?,?,?,?,?) returning id")
            .params(user,kind,parent,alias,text).query(UUID.class).single();
    }

    void delete(UUID user,UUID id) {
        if(db.sql("delete from community_content where user_id=? and id=?").params(user,id).update()==0)
            throw Workspace.missing();
    }

    void like(UUID user,UUID id,boolean on) {
        if(on) db.sql("insert into community_likes(user_id,content_id) values (?,?) on conflict do nothing")
            .params(user,id).update();
        else db.sql("delete from community_likes where user_id=? and content_id=?").params(user,id).update();
    }

    void report(UUID user,UUID id,String reason) {
        db.sql("insert into content_reports(user_id,content_id,reason) values(?,?,?)")
            .params(user,id,reason).update();
    }
}
