---
id: 012
title: Bring the CLAUDE.md files up to date after the multi-school merge and dependency updates
status: todo
base_branch: master
model_hint: sonnet
depends_on: []
---

## Context
The agent instructions were last updated in `e83a83e` (podman). Since then a lot of things changed on `master` and none of
them made it into the `CLAUDE.md` files:

| Commit | Change | Affects |
|---|---|---|
| `167dc90` | `multischool` merged into `master` (`feat(server): multi-school support`). `origin/multischool` is fully contained in `master` now. | root, server, web |
| `34624c1` | Version bump to 2.0.0 (`build.gradle.kts`, `web/package.json`) | – |
| `204d413` | V11 comment rewritten: Flyway expands `${...}` placeholders **even inside SQL comments** | server |
| `c33c15e`, `22dfbca`, `0ad4d7f`, `db10900` | Renovate config rewrite; Maven resolution moved to the Google Maven Central mirror (`maven-central.storage-download.googleapis.com`) in `settings.gradle.kts`, `server/build.gradle.kts`, `buildSrc/build.gradle.kts`, new `buildSrc/settings.gradle.kts` (Gradle Plugin Portal stays) | root |
| `7022b98` | Docker images → `eclipse-temurin:25.0.5.1_2` | – (info only) |
| `dbc27cf` | pnpm 12.8.1 → 12.29.0 (`packageManager`) | web (optional) |
| `e2c2263` | Kotlin 2.4.0 → 2.5.0, Ktor 3.5.0 → 3.6.2, kotlinx.serialization 1.11 → 1.13, Exposed 1.3 → 1.6.1, Flyway 12.9 → 12.11, logback 1.5 → 1.6, caffeine 3.2 → 3.3, Gradle wrapper 9.6.0 → 9.9.3 | root, server |
| `65bc9bb` | Flyway 12 → **13.13.0** (major) | server |
| `4762416`, `948d329` | Vite 8.0.16 → 8.4.2; Prettier update reformatted three `.svelte` files | web (optional) |
| `9d9ebc2` | JVM toolchain 21 → **25**: `kotlin { jvmToolchain(25) }` in `server/build.gradle.kts`, `gradle/gradle-daemon-jvm.properties` (foojay URLs, version 25), CI `java-version: 25` | root, server |

Read: `CLAUDE.md`, `server/CLAUDE.md`, `web/CLAUDE.md`, `issues/README.md`, `gradle/libs.versions.toml`, `web/package.json`,
`settings.gradle.kts`, `server/build.gradle.kts`, `server/src/main/kotlin/cz/jeme/bacache/Modules.kt`,
`.../service/Syncer.kt`, `.../service/ConfigService.kt`, `.../routing/SchoolRouting.kt`, `.../util/SchoolAccessUtil.kt`,
`.../DatabaseRegistry.kt`, `server/dev/config/schools.example.conf`, `.env.dev.example`.

## Goal
All three `CLAUDE.md` files describe the current `master` (multi-school, v2.0.0, current toolchain and library versions)
and no longer refer to the `master` / `multischool` split. Nothing else changes.

## Scope
- `CLAUDE.md`
- `server/CLAUDE.md`
- `web/CLAUDE.md`
- This issue file (report).

## Out of scope
- `issues/_TEMPLATE.md` (`base_branch: master | multischool`) and `issues/README.md`. Note in the report only.
- Old issues 003–011: their `base_branch: multischool` is history, leave it.
- `.claude/agents/*.md`: check them for the same stale facts (branches, versions) and **report** what you find, don't edit them.
- Git hooks (`.git/hooks/*`, error messages in Czech; the author's own commits use the scope `migration` and no scope,
  which the hook would reject). Note only.
- CI (`.github/workflows/`): `compile-server.yml` runs `:server:compileKotlin :server:testClasses` (not the migrator),
  `check-web.yml` installs without `--frozen-lockfile` and doesn't run `build`. That differs from the root "Verification"
  section. Note only; don't change CI or the verification commands to match.
- Any code, build script, dependency or migration.

## Design / decisions
General rule: **exact library versions live only in `server/CLAUDE.md` and `web/CLAUDE.md`** (major.minor, as now). The root
file names the libraries without numbers and points to those tables, so the next Renovate update leaves only one place stale.

### Root `CLAUDE.md`
1. **Project state → Branches:** replace with: `master` is the only working branch and supports multiple schools (v2.0.0,
   merged in `167dc90`). `multischool` is fully merged and no longer a target; issues use `base_branch: master`.
   Older issues that say `multischool` are historical.
2. **Repo structure table:** add `server/dev/config/` (`schools.example.conf`, the template for the per-school config
   `schools.conf` with `bakalari.url`, `first_refresh_token`, `class_ids`, `legacy`). Keep the existing rows.
3. **General code rules → versions:** replace "(Kotlin 2.4, Ktor 3.5, Exposed 1.x, Svelte 5, …)" with a version-free
   sentence pointing to the "Stack and versions" tables in `server/CLAUDE.md` and `web/CLAUDE.md`.
4. **Boundaries → network:** "only for the Maven/npm registries" is now incomplete. Name what the build actually uses:
   the Google Maven Central mirror and Maven Central, the Gradle Plugin Portal, Gradle distributions (wrapper), the
   foojay JDK toolchain download (only if JDK 25 is missing locally) and the npm registry. Nothing else.
5. **Verification:** add one line that the server build needs JDK 25 (Gradle toolchain; auto-provisioned via foojay
   when missing). Commands stay as they are.

### `server/CLAUDE.md`
1. **Stack and versions table:**
   - Kotlin `2.4, JVM 21` → `2.5, JVM 25` (toolchain in `server/build.gradle.kts`, Gradle daemon JVM in `gradle/gradle-daemon-jvm.properties`).
   - Ktor `3.5` → `3.6`. kotlinx.serialization `1.11` → `1.13`. Flyway `12` → `13`. Exposed `1.x` and Koin `4.2` stay.
   - Optional new row: Gradle 9.9 (wrapper), repositories = Google Maven mirror first, then Maven Central.
2. **Package structure:**
   - `model/config/`: drop "(`multischool` branch only)"; describe it as the `schools.conf` structure + `SchoolsConfigReader.kt`
     (`readSchoolsConfig`, `parseBakalariUrl`).
   - `service/`: the rule `class XService(...) : Service` is not true for every class: `Syncer` and `ConfigService` don't
     implement `Service`, and `Syncer` has no `Service` suffix. State the rule for new services and name these two as
     the existing exceptions (don't rename them).
   - `util/`: add `SchoolAccessUtil` (`hasSchoolAccess`).
   - Optionally mention `model/TimetableEntity.kt` / `NamedTimetableEntity.kt` at the `model/` root.
3. **Conventions → Routes:** add the multi-school rule from issues 005/006: school-scoped data is under
   `/schools/{schoolUuid}/…`; check access with `hasSchoolAccess(userUuid, schoolId)`, and a missing **or** inaccessible
   school is `404 "School not found"` (pattern in `routing/SchoolRouting.kt`; class/teacher routes filter by access too).
4. **Migrations:**
   - Placeholders: list them exactly (`${legacySchoolName}`, `${legacyBakalariUrl}`, `${legacyBakalariFirstRefreshToken}`),
     filled from the school marked `legacy = true` in `schools.conf` (`databaseModule` in `Modules.kt`).
   - New warning: Flyway expands `${...}` **everywhere in the file, including SQL comments** (see `204d413`). Never
     write `${` in a migration except for a real placeholder.
5. **Bakaláři and synchronization:**
   - Remove "(on `master` as `service/sync/SyncerService.kt`)"; it's `service/Syncer.kt`, class `Syncer`, one
     `BakalariClient` per school, guarded by a mutex.
   - Refresh-token rotation stays as is, but say the token is stored per school (`BakalariClientsTable`;
     the old `RefreshTokenTable` is gone).
   - Class IDs: remove "`BAKALARI_CLASS_IDS` on `master`"; they come only from `bakalari.class_ids` in `schools.conf`
     (path via `SCHOOLS_CONFIG_PATH` → `config.schools` in `application.conf`).
6. **Entry point paragraph:** mention that `schools.conf` is read already when `DatabaseRegistry` is created
   (legacy placeholders), before `ConfigService.loadSchools()` (see issue 011 report).

### `web/CLAUDE.md`
Versions in the table still match (`svelte` 5, Tailwind 4, shadcn-svelte 1.x / bits-ui 2, TypeScript 6, ESLint 10, ky 2).
1. **Structure:** `src/lib/api.svelte.ts` row: classes and teachers are loaded per school (`fetchSchools`,
   `fetchSchoolClasses(schoolUuid)`, `fetchSchoolTeachers(schoolUuid)`); the timetable page has a school picker.
   `src/types/` now includes `school.d.ts`.
2. Optional: Vite 8 and pnpm 12 rows in the stack table; one line that Prettier is pinned via the lockfile and a
   Prettier update can reformat files (`948d329`), so `lint` failures in untouched files are not the agent's to fix.
3. Optional: undocumented helpers `src/lib/portal.ts`, `return.ts`, `utils.ts` (shadcn `cn`). Add only if a one-line
   description is clear from the code.

## Acceptance criteria
- [ ] No `CLAUDE.md` mentions `multischool` as a working branch, `SyncerService`, `service/sync/`, `BAKALARI_CLASS_IDS`
      or "branch only" / "on `master` as" distinctions (`rg -n 'multischool|SyncerService|BAKALARI_CLASS_IDS' CLAUDE.md server/CLAUDE.md web/CLAUDE.md` is empty or only historical).
- [ ] The root `CLAUDE.md` contains no library version numbers; `server/CLAUDE.md` says Kotlin 2.5, JVM 25, Ktor 3.6,
      Flyway 13, kotlinx.serialization 1.13, each matching `gradle/libs.versions.toml` / `server/build.gradle.kts`.
- [ ] `web/CLAUDE.md` versions match `web/package.json`.
- [ ] The network boundary in the root file names every host the build is configured to use, and nothing more.
- [ ] `server/CLAUDE.md` documents `hasSchoolAccess` + the 404 rule, the exact Flyway placeholders, and the
      "Flyway expands `${}` in comments" warning.
- [ ] Every file, class and function named in the three files exists on `master` (spot-check with `rg`/`ls`).
- [ ] Only the three `CLAUDE.md` files and this issue file are changed. Style, headings and table layout stay as they are;
      no unrelated rewording.
- [ ] The report lists what was found in `.claude/agents/*.md`, `issues/_TEMPLATE.md`, the hooks and CI (not fixed).

## Verification
```bash
git diff --stat master...HEAD     # only CLAUDE.md, server/CLAUDE.md, web/CLAUDE.md, issues/012-*.md
rg -n 'multischool|SyncerService|BAKALARI_CLASS_IDS|JVM 21|Flyway \| 12' CLAUDE.md server/CLAUDE.md web/CLAUDE.md
```
No Gradle / pnpm commands are needed; no code changes. Commit the docs as `docs(agent): ...`.
Known failures on base branch: –

## Report
<!-- filled in by the agent according to issues/README.md -->
