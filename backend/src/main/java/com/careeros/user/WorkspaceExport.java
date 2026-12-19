package com.careeros.user;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class WorkspaceExport {
    private final JdbcClient db;
    WorkspaceExport(JdbcClient db) { this.db=db; }

    // New tables and columns stay private until explicitly reviewed for export.
    private record Projection(String table,String columns) {}
    private static final List<Projection> FIELDS=List.of(
        new Projection("job_applications","id,company,job_title,description,job_url,location,employment_type,applied_on,deadline,salary,source,status,notes,resume_id,created_at,updated_at"),
        new Projection("application_status_history","id,application_id,status,changed_at"),
        new Projection("interviews","id,application_id,starts_at,time_zone,round,type,meeting_url,status,preparation_notes,feedback,result,reminder_minutes,created_at,updated_at"),
        new Projection("skills","id,name,category,proficiency,progress,target_date,created_at,updated_at"),
        new Projection("skill_resources","skill_id,url"),
        new Projection("skill_roles","skill_id,role_name"),
        new Projection("resumes","id,series_id,version,name,is_default,size_bytes,created_at"),
        new Projection("career_goals","id,title,category,priority,deadline,progress,created_at,updated_at"),
        new Projection("goal_milestones","id,goal_id,title,completed,position"),
        new Projection("notifications","id,category,source_id,message,read_at,created_at"),
        new Projection("notification_preferences","time_zone,interviews,applications,goals,learning,account_events,recommendations,community"),
        new Projection("ai_consent","granted_at"),
        new Projection("ai_usage","id,operation,reserved_tokens,started_at,outcome"),
        new Projection("coaching_records","id,resume_id,kind,title,revision,body::text as body,updated_at"),
        new Projection("job_listings","id,company,title,location,experience,remote,url,description,updated_at,expires_at"),
        new Projection("saved_jobs","job_id,application_id"),
        new Projection("community_content","id,kind,parent_id,alias,body,hidden,created_at"),
        new Projection("community_likes","content_id"),
        new Projection("content_reports","id,content_id,reason,decision,created_at")
    );

    Map<String,List<Map<String,Object>>> rows(UUID user) {
        Map<String,List<Map<String,Object>>> result=new LinkedHashMap<>();
        for (var p:FIELDS) {
            result.put(p.table(),db.sql("select "+p.columns()+" from "+p.table()+" where user_id=?")
                .param(user).query().listOfRows());
        }
        return result;
    }
}
