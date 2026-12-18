package com.careeros.skill;

import com.careeros.common.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import static com.careeros.skill.SkillService.*;

@Repository
class SkillRepository {
    record Skill(UUID id, String name, String category, String proficiency, int progress, LocalDate targetDate) {}
    private record Link(UUID skillId, String value) {}
    private final JdbcClient db;
    SkillRepository(JdbcClient db) { this.db = db; }

    PageResult<Skill> list(UUID user, String role, String category, LearningStatus status, int page, int size) {
        String where = "from skills s where s.user_id=?";
        List<Object> args = new ArrayList<>();
        args.add(user);
        if (role!=null) {
            where += """
                 and exists (select 1 from skill_roles r where r.user_id=s.user_id
                       and r.skill_id=s.id and lower(r.role_name)=lower(?))
                """;
            args.add(role.strip());
        }
        if (category!=null) {
            where += " and lower(s.category)=lower(?)";
            args.add(category.strip());
        }
        if (status!=null) where += switch (status) {
            case NOT_STARTED -> " and s.progress=0";
            case IN_PROGRESS -> " and s.progress between 1 and 99";
            case COMPLETED -> " and s.progress=100";
        };
        return PageResult.query(db,Skill.class,page,size,"s.*",where,"s.updated_at desc,s.id",args.toArray());
    }

    Skill get(UUID user, UUID id) {
        return db.sql("select * from skills where user_id=? and id=?")
            .params(user,id).query(Skill.class).optional().orElseThrow(Workspace::missing);
    }

    Map<UUID,List<String>> resources(UUID user, List<UUID> ids) {
        return links(user,ids,"select skill_id,url as value from skill_resources");
    }

    Map<UUID,List<String>> roles(UUID user, List<UUID> ids) {
        return links(user,ids,"select skill_id,role_name as value from skill_roles");
    }

    private Map<UUID,List<String>> links(UUID user, List<UUID> ids, String query) {
        return db.sql(query+" where user_id=:user and skill_id in (:ids) order by value")
            .param("user",user).param("ids",ids).query(Link.class).list().stream()
            .collect(Collectors.groupingBy(Link::skillId,Collectors.mapping(Link::value,Collectors.toList())));
    }

    UUID save(UUID user, UUID id, SkillInput s) {
        var statement = db.sql(id==null ? """
            insert into skills(name,category,proficiency,progress,target_date,user_id)
            values (?,?,?,?,?,?) returning id
            """ : """
            update skills set name=?,category=?,proficiency=?,progress=?,target_date=?,updated_at=now()
            where user_id=? and id=? returning id
            """).params(s.name().strip(),s.category().strip(),s.proficiency().name(),s.progress(),s.targetDate(),user);
        if (id!=null) statement.param(id);
        return statement.query(UUID.class).optional().orElseThrow(Workspace::missing);
    }

    void replaceLinks(UUID user, UUID id, List<String> resources, Set<String> roles) {
        db.sql("delete from skill_resources where user_id=? and skill_id=?").params(user,id).update();
        db.sql("delete from skill_roles where user_id=? and skill_id=?").params(user,id).update();
        for (var link : resources)
            db.sql("insert into skill_resources(user_id,skill_id,url) values (?,?,?)").params(user,id,link).update();
        for (var role : roles)
            db.sql("insert into skill_roles(user_id,skill_id,role_name) values (?,?,?)").params(user,id,role).update();
    }

    void delete(UUID user, UUID id) {
        if (db.sql("delete from skills where user_id=? and id=?").params(user,id).update()==0)
            throw Workspace.missing();
    }
}
