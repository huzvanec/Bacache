CREATE TYPE daytype as ENUM ('WORK_DAY', 'WEEKEND', 'CELEBRATION', 'HOLIDAY', 'DIRECTOR_DAY', 'UNDEFINED');

CREATE TABLE IF NOT EXISTS days
(
    id              SERIAL PRIMARY KEY,
    "date"          DATE              NOT NULL UNIQUE,
    day_of_week     dayofweek         NOT NULL,
    day_type        daytype           NOT NULL,
    day_description TEXT DEFAULT NULL NULL
);

CREATE TYPE changetype AS ENUM ('CANCELLED', 'REMOVED', 'ADDED', 'ROOM_CHANGED', 'SUBSTITUTION');

CREATE TABLE IF NOT EXISTS actual_lessons
(
    id                  SERIAL PRIMARY KEY,
    hour_number         INT                     NOT NULL,
    day_id              INT                     NOT NULL,
    class_id            INT                     NOT NULL,
    subject_id          INT                     NULL,
    room_id             INT                     NULL,
    teacher_id          INT                     NULL,
    single_group_id     INT                     NULL,
    start_time          TIME                    NOT NULL,
    end_time            TIME                    NOT NULL,
    is_last_room_lesson BOOLEAN                 NOT NULL,
    topic               TEXT       DEFAULT NULL NULL,
    change_type         changetype DEFAULT NULL NULL,
    change_description  TEXT       DEFAULT NULL NULL,
    FOREIGN KEY (day_id) REFERENCES days (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (teacher_id) REFERENCES teachers (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (single_group_id) REFERENCES "groups" (id) ON DELETE RESTRICT ON UPDATE CASCADE
);