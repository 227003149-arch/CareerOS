BEGIN;
DO $$
DECLARE
  first_user uuid;
  second_user uuid;
  owned_application uuid;
  private_job uuid;
  profile_card uuid;
BEGIN
  IF (SELECT count(*) FROM flyway_schema_history WHERE version IN ('1','2','3','4','5','7','8','9') AND success) <> 8 THEN
    RAISE EXCEPTION 'Migration missing';
  END IF;
  INSERT INTO users(email,password_hash) VALUES ('test@example.invalid','fixture') RETURNING id INTO first_user;
  INSERT INTO users(email,password_hash) VALUES ('other@example.invalid','fixture') RETURNING id INTO second_user;
  INSERT INTO job_applications(user_id,company,job_title,status)
    VALUES (first_user,'Test','Developer','SAVED') RETURNING id INTO owned_application;
  BEGIN
    INSERT INTO interviews(application_id,user_id,starts_at,time_zone,round,type,status)
      VALUES (owned_application,second_user,now(),'UTC','First','Video','SCHEDULED');
    RAISE EXCEPTION 'Cross-owner interview accepted';
  EXCEPTION WHEN foreign_key_violation THEN NULL;
  END;
  INSERT INTO job_listings(user_id,company,title,location,experience,remote,url,description)
    VALUES (first_user,'Sample','Engineer','','',false,'https://example.invalid/role','Synthetic') RETURNING id INTO private_job;
  INSERT INTO saved_jobs(user_id,job_id) VALUES (first_user,private_job);
  BEGIN
    INSERT INTO saved_jobs(user_id,job_id) VALUES (second_user,private_job);
    RAISE EXCEPTION 'Private job attached to another user';
  EXCEPTION WHEN foreign_key_violation THEN NULL;
  END;
  BEGIN
    INSERT INTO saved_jobs(user_id,job_id,shared) VALUES (second_user,private_job,true);
    RAISE EXCEPTION 'Private job treated as shared';
  EXCEPTION WHEN foreign_key_violation THEN NULL;
  END;
  INSERT INTO community_content(user_id,kind,alias,body)
    VALUES (first_user,'PROFILE','Sample card','About') RETURNING id INTO profile_card;
  BEGIN
    INSERT INTO community_likes(user_id,content_id) VALUES (second_user,profile_card);
    RAISE EXCEPTION 'Like attached to a profile';
  EXCEPTION WHEN foreign_key_violation THEN NULL;
  END;
  BEGIN
    INSERT INTO community_content(user_id,kind,parent_id,body) VALUES (second_user,'COMMENT',profile_card,'Reply');
    RAISE EXCEPTION 'Reply attached to a profile';
  EXCEPTION WHEN foreign_key_violation THEN NULL;
  END;
  IF NOT EXISTS (SELECT FROM users WHERE role='USER' AND status='PENDING') THEN
    RAISE EXCEPTION 'Incorrect defaults';
  END IF;
  BEGIN
    INSERT INTO users(email,password_hash) VALUES ('TEST@example.invalid','fixture');
    RAISE EXCEPTION 'Duplicate accepted';
  EXCEPTION WHEN unique_violation THEN NULL;
  END;
END $$;
ROLLBACK;
