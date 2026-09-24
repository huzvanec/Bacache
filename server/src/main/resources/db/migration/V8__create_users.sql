CREATE TABLE IF NOT EXISTS users
(
    id            SERIAL PRIMARY KEY,
    uuid          uuid              NOT NULL UNIQUE,
    google_sub    TEXT              NOT NULL UNIQUE,
    email         TEXT              NOT NULL UNIQUE,
    invitation_id INT               NULL,
    "name"        TEXT              NOT NULL,
    picture_url   TEXT DEFAULT NULL NULL,
    FOREIGN KEY (invitation_id) REFERENCES invitations (id) ON DELETE RESTRICT ON UPDATE CASCADE
);