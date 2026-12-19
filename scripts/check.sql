DO $$
DECLARE
  first_user uuid;
  second_user uuid;
  owned_application uuid;
BEGIN
  IF (SELECT count(*) FROM flyway_schema_history WHERE version IN ('1','2','3','4','5','7','8') AND success) <> 7 THEN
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
  IF NOT EXISTS (SELECT FROM users WHERE role='USER' AND status='PENDING') THEN
    RAISE EXCEPTION 'Incorrect defaults';
  END IF;
  BEGIN
    INSERT INTO users(email,password_hash) VALUES ('TEST@example.invalid','fixture');
    RAISE EXCEPTION 'Duplicate accepted';
  EXCEPTION WHEN unique_violation THEN NULL;
  END;
END $$;
