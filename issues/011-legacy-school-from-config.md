---
id: 011
title: "Multischool: take the legacy-migration school from schools.conf instead of env"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: [010]
---

## Context
Migration `V11__more_schools.sql` converts an existing single-school database: it creates a `bakalari_clients` row and
a `schools` row for the data already in the DB. It gets the values from Flyway placeholders `${legacySchoolName}`,
`${legacyBakalariUrl}` and `${legacyBakalariFirstRefreshToken}`, built in `Modules.kt` (`databaseModule`) from the
`legacy` section of `application.conf`, which reads the env variables `LEGACY_SCHOOL_NAME`, `BAKALARI_BASE_URL`,
`BAKALARI_REFRESH_TOKEN` and `BAKALARI_CLASS_IDS`.

Problems with that:
- The env variables are mandatory (`${VAR}` in HOCON), so the server doesn't start without them, although they only
  matter once, for the migration of the production DB.
- The legacy school must end up as the same school as an entry in `schools.conf`. `ConfigService` matches schools by the
  Bakaláři URL string, so a URL from env that differs in any character (e.g. a trailing slash) creates a second school.
- `legacyBakalariClassIds` isn't used by V11 at all.

The author already changed V11: the URL now comes **only** from `${legacyBakalariUrl}`, and when the DB contains
single-school data but `${legacyBakalariUrl}` is empty, the migration fails with an explicit message. The placeholder
names are unchanged. This issue does the Kotlin side: the placeholder values come from the school marked
`legacy = true` in `schools.conf`.

Files to read (under `server/src/main/`): `kotlin/cz/jeme/bacache/Modules.kt`, `kotlin/cz/jeme/bacache/DatabaseRegistry.kt`,
`kotlin/cz/jeme/bacache/service/ConfigService.kt`, `kotlin/cz/jeme/bacache/model/config/*.kt`,
`resources/application.conf`, `resources/db/migration/V11__more_schools.sql` (read only), and the repo files
`server/dev/config/schools.example.conf`, `.env.dev.example`, `.env.prod.example`.

## Goal
The legacy migration is configured by one flag in `schools.conf`. The `legacy` section of `application.conf` and the
related env variables are gone, and the server starts without them.

## Scope
- `server/src/main/kotlin/cz/jeme/bacache/Modules.kt`
- `server/src/main/kotlin/cz/jeme/bacache/DatabaseRegistry.kt` (only `Placeholders`)
- `server/src/main/kotlin/cz/jeme/bacache/service/ConfigService.kt`
- `server/src/main/kotlin/cz/jeme/bacache/model/config/SchoolConfig.kt`
- new file `server/src/main/kotlin/cz/jeme/bacache/model/config/SchoolsConfigReader.kt`
- `server/src/main/resources/application.conf` (only the `legacy` section)
- `server/dev/config/schools.example.conf`
- `.env.dev.example`, `.env.prod.example` (only the legacy / `BAKALARI_*` lines)

## Out of scope
- Any migration file (V11 is already done by the author).
- `Syncer`, routes, the web.
- `server/dev/config/schools.conf` and `.env` (never edit them).

## Design / decisions

### `schools.conf`
`SchoolConfig` gets `val legacy: Boolean = false` (HOCON key `legacy`). At most one school may have `legacy = true`.
A flag on the school is used instead of an index into the list, so reordering the list can't silently move the
legacy data to another school.

### Reading the config once, in one place
New file `model/config/SchoolsConfigReader.kt` with:
- `fun parseBakalariUrl(raw: String): URI` – moved unchanged from `ConfigService.kt` (it is `private` there now).
- `fun readSchoolsConfig(path: String): SchoolsConfig` – the file reading and HOCON decoding moved from
  `ConfigService.loadSchools()`, plus validation: more than one `legacy = true` → `IllegalArgumentException`
  with a clear message naming the schools.

`ConfigService.loadSchools()` calls `readSchoolsConfig(cfg.property("config.schools").getString())`; the rest of it
stays as it is.

### Placeholders
- `DatabaseRegistry.Placeholders` keeps `legacySchoolName`, `legacyBakalariUrl`, `legacyBakalariFirstRefreshToken`;
  remove `legacyBakalariClassIds` (field and map entry).
- In `databaseModule`, read the config with `readSchoolsConfig(...)` and take the school with `legacy = true`:
  `legacySchoolName = school.name`,
  `legacyBakalariUrl = parseBakalariUrl(school.bakalari.url).toString()` (exactly the string `ConfigService` stores),
  `legacyBakalariFirstRefreshToken = school.bakalari.firstRefreshToken`.
  No legacy school → all three are `""`.

### Config and examples
- Remove the whole `legacy { … }` section from `application.conf`.
- `.env.dev.example`, `.env.prod.example`: remove `LEGACY_SCHOOL_NAME`, `BAKALARI_BASE_URL`, `BAKALARI_REFRESH_TOKEN`,
  `BAKALARI_CLASS_IDS` and the comments that belong only to them. Nothing else in those files changes.
- `schools.example.conf`: add `legacy: true` to the example school with a short comment:
  only for converting an existing single-school database, at most one school, can be removed after the migration ran.

## Acceptance criteria
- [ ] `application.conf` has no `legacy` section; no code reads `legacy.*` config or the four env variables.
- [ ] The placeholders come from the school with `legacy = true`; without one they are empty strings.
- [ ] The URL placeholder is produced by the same `parseBakalariUrl(...).toString()` that `ConfigService` uses.
- [ ] More than one `legacy = true` fails at startup with a clear message.
- [ ] `schools.conf` is parsed by one shared function used by both `databaseModule` and `ConfigService`.
- [ ] The example files are updated as described; no migration file changed.
- [ ] The diff touches only files from "Scope".

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
rg -n 'legacy\.|LEGACY_|BAKALARI_(BASE_URL|REFRESH_TOKEN|CLASS_IDS)' server/src .env.dev.example .env.prod.example   # only V11 placeholders may remain
```
Known failures on base branch: –

## Report
**Result:** done
**Branch:** agent/011-legacy-school-from-config (commits: see `git log`)

### What I did
- New `SchoolsConfigReader.kt` with `parseBakalariUrl` (moved unchanged) and `readSchoolsConfig(path)` (file reading, HOCON decoding, fails on more than one `legacy = true` and names the schools).
- `SchoolConfig` gets `legacy: Boolean = false`.
- `ConfigService.loadSchools()` now calls `readSchoolsConfig`.
- `databaseModule` takes the placeholders from the school with `legacy = true`, or `""` when there is none. The URL is `parseBakalariUrl(...).toString()`.
- `Placeholders` no longer has `legacyBakalariClassIds`.
- Removed the `legacy` section from `application.conf` and the four env variables from both `.env.*.example`.
- `schools.example.conf` has `legacy: true` with a comment.

### Verification
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain` → OK
- `rg` for legacy config and env names → only a comment in V11 remains
- reviewer → no blocking findings

### Decisions
- –

### Not verified
- Runtime: V11 against a real single-school DB, and the startup failure with two `legacy = true` schools.

### Questions / notes
- `databaseModule` now needs `schools.conf` at DB init, before `ConfigService`. A missing file fails earlier than before.
