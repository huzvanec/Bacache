CREATE TABLE IF NOT EXISTS teachers
(
    id           SERIAL PRIMARY KEY,
    bakalari_id  TEXT              NOT NULL UNIQUE,
    uuid         UUID              NOT NULL UNIQUE,
    abbreviation TEXT DEFAULT NULL NULL,
    "name"       TEXT DEFAULT NULL NULL
);

CREATE TABLE IF NOT EXISTS classes
(
    id               SERIAL PRIMARY KEY,
    bakalari_id      TEXT              NOT NULL UNIQUE,
    uuid             UUID              NOT NULL UNIQUE,
    abbreviation     TEXT DEFAULT NULL NULL,
    "name"           TEXT DEFAULT NULL NULL,
    class_teacher_id INT  DEFAULT NULL NULL,
    FOREIGN KEY (class_teacher_id) REFERENCES teachers (id) ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS rooms
(
    id           SERIAL PRIMARY KEY,
    bakalari_id  TEXT              NOT NULL UNIQUE,
    uuid         UUID              NOT NULL UNIQUE,
    abbreviation TEXT DEFAULT NULL NULL,
    "name"       TEXT DEFAULT NULL NULL
);

CREATE TABLE IF NOT EXISTS groups
(
    id           SERIAL PRIMARY KEY,
    bakalari_id  TEXT              NOT NULL UNIQUE,
    uuid         UUID              NOT NULL UNIQUE,
    class_id     INT               NOT NULL,
    abbreviation TEXT DEFAULT NULL NULL,
    "name"       TEXT DEFAULT NULL NULL,
    FOREIGN KEY (class_id) REFERENCES classes (id) ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS subjects
(
    id           SERIAL PRIMARY KEY,
    bakalari_id  TEXT              NOT NULL UNIQUE,
    uuid         UUID              NOT NULL UNIQUE,
    abbreviation TEXT DEFAULT NULL NULL,
    "name"       TEXT DEFAULT NULL NULL
);