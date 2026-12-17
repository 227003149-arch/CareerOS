package com.careeros.user;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ProfileRepository {
    private final JdbcClient db;
    ProfileRepository(JdbcClient db) { this.db=db; }

    ProfileService.Account read(UUID id) {
        return db.sql("select u.email,u.role,p.* from users u join user_profiles p on p.user_id=u.id where u.id=?")
            .param(id).query((r,n) -> new ProfileService.Account(id,r.getString("email"),r.getString("role"),
                new Profile(r.getString("full_name"),r.getString("education"),r.getString("college"),
                    r.getObject("graduation_year",Integer.class),r.getString("interests"),r.getString("preferred_roles"),
                    r.getString("location"),r.getString("experience"),r.getString("technical_skills"),
                    r.getString("github"),r.getString("linkedin"),r.getString("portfolio"),r.getString("picture")))).single();
    }

    void save(UUID id, Profile p, String picture) {
        db.sql("""
            update user_profiles set full_name=?, education=?, college=?, graduation_year=?, interests=?,
              preferred_roles=?, location=?, experience=?, technical_skills=?, github=?, linkedin=?, portfolio=?, picture=?
            where user_id=?
            """).params(p.fullName().strip(),p.education(),p.college(),p.graduationYear(),p.interests(),
                p.preferredRoles(),p.location(),p.experience(),p.technicalSkills(),p.github(),p.linkedin(),
                p.portfolio(),picture,id).update();
    }
}
