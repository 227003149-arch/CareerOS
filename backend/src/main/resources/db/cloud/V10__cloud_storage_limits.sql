-- Only the dedicated cloud schema tracks this shared allowance.
CREATE TABLE cloud_storage_usage (
    singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
    usage_day date NOT NULL,
    downloads integer NOT NULL CHECK (downloads BETWEEN 0 AND 40)
);
INSERT INTO cloud_storage_usage (usage_day,downloads)
VALUES ((now() AT TIME ZONE 'UTC')::date,0);
