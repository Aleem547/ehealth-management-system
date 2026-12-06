-- pgvector adds the "vector" column type and similarity search to PostgreSQL
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE kb_chunks (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source         VARCHAR(200) NOT NULL,   -- file name, e.g. visiting-policy.md
    section        VARCHAR(300) NOT NULL,   -- heading, e.g. Cardiology ward
    chunk_index    INT          NOT NULL,   -- position within the document
    content        TEXT         NOT NULL,
    -- Fingerprint of the whole document. If the file hasn't changed,
    -- we skip it on the next startup instead of paying to embed it again.
    document_hash  CHAR(64)     NOT NULL,
    embedding      vector(768)  NOT NULL,   -- nomic-embed-text gives 768 numbers
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_kb_chunks_position UNIQUE (source, chunk_index)
);

-- HNSW is an index for "find the closest vectors". Without it, every search
-- would compare the question against every chunk one by one.
CREATE INDEX idx_kb_chunks_embedding ON kb_chunks USING hnsw (embedding vector_cosine_ops);