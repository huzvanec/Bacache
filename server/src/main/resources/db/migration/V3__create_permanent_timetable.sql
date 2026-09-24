CREATE TYPE dayofweek AS ENUM ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY');

CREATE TABLE IF NOT EXISTS permanent_lessons
(
    id                  SERIAL PRIMARY KEY,
    hour_number         INT       NOT NULL,
    class_id            INT       NOT NULL,
    subject_id          INT       NOT NULL,
    room_id             INT       NOT NULL,
    teacher_id          INT       NOT NULL,
    single_group_id     INT       NULL,
    day_of_week         dayofweek NOT NULL,
    start_time          TIME      NOT NULL,
    end_time            TIME      NOT NULL,
    cycles              TEXT[]    NOT NULL,
    is_last_room_lesson BOOLEAN   NOT NULL,
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (teacher_id) REFERENCES teachers (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (single_group_id) REFERENCES "groups" (id) ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS week_cycles
(
    id      SERIAL PRIMARY KEY,
    monday  DATE NOT NULL UNIQUE,
    "cycle" TEXT NOT NULL
);