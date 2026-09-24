CREATE TABLE IF NOT EXISTS system_settings
(
    id      SERIAL PRIMARY KEY,
    "key"   TEXT NOT NULL UNIQUE,
    "value" TEXT NOT NULL
);