DO $$
BEGIN
  IF NOT EXISTS (SELECT FROM flyway_schema_history WHERE version='1' AND success) THEN
    RAISE EXCEPTION 'Migration missing';
  END IF;
  INSERT INTO users(email,password_hash) VALUES ('test@example.invalid','fixture');
  IF NOT EXISTS (SELECT FROM users WHERE role='USER' AND status='PENDING') THEN
    RAISE EXCEPTION 'Incorrect defaults';
  END IF;
  BEGIN
    INSERT INTO users(email,password_hash) VALUES ('TEST@example.invalid','fixture');
    RAISE EXCEPTION 'Duplicate accepted';
  EXCEPTION WHEN unique_violation THEN NULL;
  END;
END $$;
