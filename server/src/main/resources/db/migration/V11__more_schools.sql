-- ===========================================================================
-- Podpora více škol (více Bakaláři serverů)
-- Nahrazuje nikdy nespuštěnou V11__more_schools.sql
-- ===========================================================================

CREATE TABLE IF NOT EXISTS bakalari_clients
(
    id                       SERIAL PRIMARY KEY,
    url                      TEXT NOT NULL UNIQUE,
    refresh_token            TEXT,
    refresh_token_updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS schools
(
    id                 SERIAL PRIMARY KEY,
    uuid               UUID NOT NULL UNIQUE,
    bakalari_client_id INT  NOT NULL UNIQUE,
    "name"             TEXT NOT NULL,
    FOREIGN KEY (bakalari_client_id) REFERENCES bakalari_clients (id) ON DELETE RESTRICT ON UPDATE CASCADE
);

-- ---------------------------------------------------------------------------
-- Přenos stávající školy a refresh tokenu (jen pokud DB už obsahuje data)
--
-- Hodnoty legacy placeholderů pochází ze školy označené v schools.conf jako `legacy = true`.
-- URL je normalizovaná stejně jako v ConfigService, takže se škola po startu spáruje s konfigurací.
-- ---------------------------------------------------------------------------

DO
$$
    BEGIN
        IF (EXISTS (SELECT 1 FROM actual_lessons)
            OR EXISTS (SELECT 1 FROM classes)
            OR EXISTS (SELECT 1 FROM days)
            OR EXISTS (SELECT 1 FROM groups)
            OR EXISTS (SELECT 1 FROM permanent_lessons)
            OR EXISTS (SELECT 1 FROM rooms)
            OR EXISTS (SELECT 1 FROM subjects)
            OR EXISTS (SELECT 1 FROM teachers)
            OR EXISTS (SELECT 1 FROM week_cycles))
            AND NULLIF('${legacyBakalariUrl}', '') IS NULL THEN
            RAISE EXCEPTION 'The database contains single-school data. Mark the school it belongs to with "legacy = true" in schools.conf.';
        END IF;
    END
$$;

INSERT INTO bakalari_clients (url, refresh_token, refresh_token_updated_at)
SELECT '${legacyBakalariUrl}',
       -- token z DB je ten aktuální (rotuje se při každém loginu), token z configu je jen záloha
       COALESCE(
               refresh_token.refresh_token,
               NULLIF('${legacyBakalariFirstRefreshToken}', '')
       ),
       refresh_token.updated_at
FROM (SELECT 1) AS one
         LEFT JOIN refresh_token ON refresh_token.id = 1
WHERE NULLIF('${legacyBakalariUrl}', '') IS NOT NULL
  AND (EXISTS (SELECT 1 FROM actual_lessons)
    OR EXISTS (SELECT 1 FROM classes)
    OR EXISTS (SELECT 1 FROM days)
    OR EXISTS (SELECT 1 FROM groups)
    OR EXISTS (SELECT 1 FROM permanent_lessons)
    OR EXISTS (SELECT 1 FROM rooms)
    OR EXISTS (SELECT 1 FROM subjects)
    OR EXISTS (SELECT 1 FROM teachers)
    OR EXISTS (SELECT 1 FROM week_cycles));

INSERT INTO schools (uuid, bakalari_client_id, name)
SELECT uuidv7(), bakalari_clients.id, '${legacySchoolName}'
FROM bakalari_clients;

-- ---------------------------------------------------------------------------
-- school_id ve všech entitách rozvrhu
--
-- Tabulky se složeným UNIQUE (school_id, …) nemají samostatný index na school_id,
-- protože ho pokrývá ten unikátní (school_id je v něm první).
-- ---------------------------------------------------------------------------

-- teachers
ALTER TABLE teachers
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE teachers
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE teachers
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE teachers
    DROP CONSTRAINT teachers_bakalari_id_key;
ALTER TABLE teachers
    ADD CONSTRAINT uidx_teachers_school_bakalari UNIQUE (school_id, bakalari_id);

-- classes
ALTER TABLE classes
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE classes
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE classes
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE classes
    DROP CONSTRAINT classes_bakalari_id_key;
ALTER TABLE classes
    ADD CONSTRAINT uidx_classes_school_bakalari UNIQUE (school_id, bakalari_id);

-- rooms
ALTER TABLE rooms
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE rooms
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE rooms
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE rooms
    DROP CONSTRAINT rooms_bakalari_id_key;
ALTER TABLE rooms
    ADD CONSTRAINT uidx_rooms_school_bakalari UNIQUE (school_id, bakalari_id);

-- groups
ALTER TABLE groups
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE groups
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE groups
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE groups
    DROP CONSTRAINT groups_bakalari_id_key;
ALTER TABLE groups
    ADD CONSTRAINT uidx_groups_school_bakalari UNIQUE (school_id, bakalari_id);

-- subjects
ALTER TABLE subjects
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE subjects
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE subjects
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE subjects
    DROP CONSTRAINT subjects_bakalari_id_key;
ALTER TABLE subjects
    ADD CONSTRAINT uidx_subjects_school_bakalari UNIQUE (school_id, bakalari_id);

-- days
ALTER TABLE days
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE days
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE days
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE days
    DROP CONSTRAINT days_date_key;
ALTER TABLE days
    ADD CONSTRAINT uidx_days_school_date UNIQUE (school_id, date);

-- week_cycles
ALTER TABLE week_cycles
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE week_cycles
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE week_cycles
    ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE week_cycles
    DROP CONSTRAINT week_cycles_monday_key;
ALTER TABLE week_cycles
    ADD CONSTRAINT uidx_week_cycles_school_monday UNIQUE (school_id, monday);

-- permanent_lessons
ALTER TABLE permanent_lessons
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE permanent_lessons
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE permanent_lessons
    ALTER COLUMN school_id SET NOT NULL;
CREATE INDEX ON permanent_lessons (school_id);

-- actual_lessons
ALTER TABLE actual_lessons
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE actual_lessons
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE actual_lessons
    ALTER COLUMN school_id SET NOT NULL;
CREATE INDEX ON actual_lessons (school_id);

-- ---------------------------------------------------------------------------
-- Úklid starých nastavení
-- ---------------------------------------------------------------------------

-- Refresh token je teď uložený v tabulce bakalari_clients
DROP TABLE refresh_token;

-- Smaž legacy nastavení, která byla jen pro jednu školu
DELETE
FROM system_settings
WHERE key IN ('bakalari_base_url', 'bakalari_first_refresh_token', 'bakalari_class_ids');

-- ---------------------------------------------------------------------------
-- Přístup ke školám
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS school_access
(
    id        SERIAL PRIMARY KEY,
    school_id INT NOT NULL,
    user_id   INT NOT NULL,
    FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT uidx_school_user UNIQUE (school_id, user_id)
);

-- Stávající uživatelé dostanou přístup ke stávající škole
INSERT INTO school_access (school_id, user_id)
SELECT schools.id, users.id
FROM schools
         CROSS JOIN users;

-- Pozvánka určuje první školu, ke které uživatel po registraci získá přístup
ALTER TABLE invitations
    ADD COLUMN school_id INT REFERENCES schools (id) ON DELETE RESTRICT ON UPDATE CASCADE;
UPDATE invitations
SET school_id = (SELECT min(id) FROM schools);
ALTER TABLE invitations
    ALTER COLUMN school_id SET NOT NULL;