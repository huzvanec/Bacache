CREATE TABLE IF NOT EXISTS refresh_token
(
    id            INT PRIMARY KEY,
    refresh_token TEXT                     NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ensure_single_refresh_token CHECK (id = 1)
);