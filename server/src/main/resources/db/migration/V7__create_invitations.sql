CREATE TABLE IF NOT EXISTS invitations
(
    id         SERIAL PRIMARY KEY,
    token      TEXT                   NOT NULL UNIQUE,
    email      TEXT                   NOT NULL,
    created_at TIMESTAMP              NOT NULL,
    expires_at TIMESTAMP              NOT NULL,
    used_at    TIMESTAMP DEFAULT NULL NULL
);

CREATE TABLE IF NOT EXISTS oauth_state
(
    "state"       TEXT PRIMARY KEY,
    invitation_id INT       NOT NULL UNIQUE,
    created_at    TIMESTAMP NOT NULL,
    FOREIGN KEY (invitation_id) REFERENCES invitations (id) ON DELETE CASCADE ON UPDATE CASCADE
);