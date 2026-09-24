CREATE TABLE IF NOT EXISTS actual_updates
(
    id         SERIAL PRIMARY KEY,
    class_id   INT       NOT NULL,
    monday     DATE      NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT uidx_class_to_week UNIQUE (class_id, monday)
);