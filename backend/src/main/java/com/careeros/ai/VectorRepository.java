package com.careeros.ai;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class VectorRepository {
    record Hit(int ordinal, String excerpt, double similarity) {}
    private final JdbcClient db;
    VectorRepository(JdbcClient db) { this.db=db; }

    int delete(UUID user, UUID version) {
        return db.sql("delete from document_embeddings where user_id=? and resume_id=?").params(user,version).update();
    }

    void replace(UUID user, UUID grant, UUID version, List<String> parts, List<float[]> vectors) {
        delete(user,version);
        for (int i=0;i<parts.size();i++) {
            db.sql("""
                insert into document_embeddings(user_id,grant_id,resume_id,model,ordinal,content,embedding)
                values (?,?,?,?,?,?,cast(? as vector))
                """).params(user,grant,version,LocalEmbeddings.MODEL,i,parts.get(i),Arrays.toString(vectors.get(i))).update();
        }
    }

    boolean exists(UUID user, UUID grant, UUID version) {
        return db.sql("""
            select exists(select from document_embeddings
                where user_id=? and grant_id=? and resume_id=? and model=?)
            """).params(user,grant,version,LocalEmbeddings.MODEL).query(Boolean.class).single();
    }

    List<Hit> nearest(UUID user, UUID grant, UUID version, float[] query) {
        return db.sql("""
            select ordinal,content,1 - (embedding <=> cast(? as vector)) as similarity
            from document_embeddings
            where user_id=? and grant_id=? and resume_id=? and model=?
            order by similarity desc, ordinal limit 5
            """).params(Arrays.toString(query),user,grant,version,LocalEmbeddings.MODEL)
            .query((r,n)->new Hit(r.getInt(1),r.getString(2),r.getDouble(3))).list();
    }
}
