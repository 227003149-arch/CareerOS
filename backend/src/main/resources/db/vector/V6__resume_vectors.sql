-- Requires a pgvector-capable server. Production operators can pre-provision the extension.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE TABLE document_embeddings (
    user_id uuid NOT NULL,
    grant_id uuid NOT NULL,
    resume_id uuid NOT NULL,
    model varchar(100) NOT NULL,
    ordinal integer NOT NULL CHECK (ordinal >= 0),
    content text NOT NULL CHECK (length(content) BETWEEN 1 AND 900),
    embedding vector(512) NOT NULL,
    PRIMARY KEY (user_id, resume_id, model, ordinal),
    FOREIGN KEY (user_id, grant_id) REFERENCES ai_consent(user_id, grant_id) ON DELETE CASCADE,
    FOREIGN KEY (user_id, resume_id) REFERENCES resumes(user_id, id) ON DELETE CASCADE
);
