-- These views expose no HTTP routes. Each query in the repositories binds an owner.
CREATE VIEW workspace_deadlines AS
SELECT user_id, 'APPLICATION' AS category, id AS source_id, deadline AS due_on,
       company || ' · ' || job_title AS title
FROM job_applications
WHERE deadline IS NOT NULL AND status IN ('SAVED','APPLIED','SHORTLISTED','INTERVIEW')
UNION ALL
SELECT user_id, 'GOAL', id, deadline, title FROM career_goals
WHERE deadline IS NOT NULL AND progress < 100
UNION ALL
SELECT user_id, 'LEARNING', id, target_date, name FROM skills
WHERE target_date IS NOT NULL AND progress < 100;

CREATE VIEW workspace_activity AS
SELECT h.user_id, 'APPLICATION' AS category, h.application_id AS source_id,
       a.company || ' · ' || a.job_title || ' · ' || h.status AS title, h.changed_at AS occurred_at
FROM application_status_history h JOIN job_applications a
ON a.user_id=h.user_id AND a.id=h.application_id
UNION ALL
SELECT i.user_id, 'INTERVIEW', i.id, a.company || ' · ' || i.round || ' · ' || i.status, i.updated_at
FROM interviews i JOIN job_applications a ON a.user_id=i.user_id AND a.id=i.application_id
UNION ALL
SELECT user_id, 'LEARNING', id, name, updated_at FROM skills
UNION ALL
SELECT user_id, 'GOAL', id, title, updated_at FROM career_goals
UNION ALL
SELECT user_id, 'RESUME', id, name, created_at FROM resumes;
