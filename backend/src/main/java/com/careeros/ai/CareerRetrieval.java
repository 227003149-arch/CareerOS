package com.careeros.ai;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import static com.careeros.ai.CoachStore.Source;

@Repository
class CareerRetrieval {
    private final JdbcClient db;
    private final VectorRepository resumes;
    CareerRetrieval(JdbcClient db,VectorRepository resumes) { this.db=db; this.resumes=resumes; }

    record Citation(String source,String excerpt,double similarity) {}

    // Ephemeral snapshots prevent stale workspace vectors from surviving edits or account deletion.
    @Transactional
    List<Citation> rank(UUID user, UUID grant, UUID version, List<Source> rows,List<float[]> vectors,String query) {
        db.sql("""
            create temporary table coaching_context (
              user_id uuid, grant_id uuid, category text, content text, embedding vector(512)
            ) on commit drop
            """).update();
        for (int i=0;i<rows.size();i++) {
            var row=rows.get(i);
            db.sql("insert into pg_temp.coaching_context values (?,?,?,?,cast(? as vector))")
                .params(user,grant,row.category(),row.content(),Arrays.toString(vectors.get(i+1))).update();
        }
        float[] needle=vectors.getFirst();
        var found=new ArrayList<>(db.sql("""
            select category,content,1-(embedding <=> cast(? as vector)) as relevance
            from pg_temp.coaching_context where user_id=? and grant_id=?
            order by relevance desc,category,content
            """).params(Arrays.toString(needle),user,grant)
            .query((rs,n)->new Citation(rs.getString(1),rs.getString(2),rs.getDouble(3))).list());
        if (version!=null) {
            for (var hit:resumes.nearest(user,grant,version,needle)) {
                found.add(new Citation("Résumé · passage "+(hit.ordinal()+1),hit.excerpt(),hit.similarity()));
            }
        }
        var terms=new HashSet<>(LocalEmbeddings.words(query));
        return found.stream().filter(hit->hit.similarity>0 &&
            !Collections.disjoint(terms,LocalEmbeddings.words(hit.source+" "+hit.excerpt)))
            .sorted(Comparator.comparingDouble(Citation::similarity).reversed()).limit(4).toList();
    }
}
