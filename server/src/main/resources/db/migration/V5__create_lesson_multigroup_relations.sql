CREATE TABLE IF NOT EXISTS permanent_lesson_multigroups
(
    id                  SERIAL PRIMARY KEY,
    group_id            INT  NOT NULL,
    permanent_lesson_id INT  NOT NULL,
    FOREIGN KEY (group_id) REFERENCES "groups" (id) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (permanent_lesson_id) REFERENCES permanent_lessons (id) ON DELETE CASCADE ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS actual_lesson_multigroups
(
    id               SERIAL PRIMARY KEY,
    group_id         INT NOT NULL,
    actual_lesson_id INT NOT NULL,
    FOREIGN KEY (group_id) REFERENCES "groups" (id) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (actual_lesson_id) REFERENCES actual_lessons (id) ON DELETE CASCADE ON UPDATE CASCADE
);