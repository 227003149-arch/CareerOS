-- Provisioner only. Consume the single result privately. Never run in an interactive SQL editor.
DO $setup$
DECLARE p text := replace(gen_random_uuid()::text || gen_random_uuid()::text,'-','');
BEGIN
    EXECUTE format('ALTER ROLE careeros PASSWORD %L',p);
    PERFORM set_config('careeros.bootstrap',p,true);
END $setup$;
SELECT current_setting('careeros.bootstrap') AS value;
