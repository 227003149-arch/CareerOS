package com.careeros.user;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class WorkspaceExport {
    private final JdbcClient db;
    WorkspaceExport(JdbcClient db) { this.db = db; }

    // Only allowlisted domain data. Document bytes are available separately via signed links.
    Map<String,List<Map<String,Object>>> rows(UUID user) {
        Map<String,List<Map<String,Object>>> result = new LinkedHashMap<>();
        for (String table : List.of("job_applications","application_status_history","interviews",
                "skills","skill_resources","skill_roles","resumes","career_goals","goal_milestones",
                "notifications","notification_preferences","ai_consent","ai_usage")) {
            var rows = db.sql("select * from "+table+" where user_id=?").param(user).query().listOfRows();
            for (var row : rows) {
                row.remove("user_id");
                row.remove("event_key");
                row.remove("sha256");
                row.remove("grant_id");
            }
            result.put(table,rows);
        }
        return result;
    }
}
