CREATE TABLE favorite
(
    id         BIGSERIAL PRIMARY KEY,
    article_id BIGINT      NOT NULL REFERENCES article (id) ON DELETE CASCADE,
    note       VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- One favorite per article. The constraint, not a check in Java code,
    -- is what stops two concurrent requests from creating a duplicate.
    CONSTRAINT uq_favorite_article UNIQUE (article_id)
);

-- Matches the default sort of GET /api/favorites
CREATE INDEX idx_favorite_created_at_id ON favorite (created_at DESC, id DESC);
