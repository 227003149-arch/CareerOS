-- A bookmark may only point to a shared listing or the member's own import.
-- The composite FK validates existing bookmarks as well as future writes.
ALTER TABLE job_listings ADD COLUMN audience text
    GENERATED ALWAYS AS (coalesce(user_id::text,'shared')) STORED,
    ADD CONSTRAINT listing_audience UNIQUE (id,audience);

ALTER TABLE saved_jobs ADD COLUMN shared boolean NOT NULL DEFAULT false;
UPDATE saved_jobs s SET shared=true
    FROM job_listings j WHERE s.job_id=j.id AND j.user_id IS NULL;
ALTER TABLE saved_jobs ADD COLUMN audience text
    GENERATED ALWAYS AS (CASE WHEN shared THEN 'shared' ELSE user_id::text END) STORED,
    ADD CONSTRAINT bookmark_audience FOREIGN KEY (job_id,audience)
        REFERENCES job_listings(id,audience) ON DELETE CASCADE;

-- Both replies and likes must refer to a post, never a profile or reply.
ALTER TABLE community_content ADD CONSTRAINT content_kind_key UNIQUE (id,kind),
    ADD COLUMN parent_kind varchar(10) GENERATED ALWAYS AS ('POST') STORED,
    ADD CONSTRAINT reply_to_post FOREIGN KEY (parent_id,parent_kind)
        REFERENCES community_content(id,kind) ON DELETE CASCADE;
ALTER TABLE community_likes ADD COLUMN target_kind varchar(10) GENERATED ALWAYS AS ('POST') STORED,
    ADD CONSTRAINT like_post FOREIGN KEY (content_id,target_kind)
        REFERENCES community_content(id,kind) ON DELETE CASCADE;
