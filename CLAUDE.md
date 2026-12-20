# Bacache – agent instructions

Bacache is a small school timetable viewer for a closed group of users (whitelist via invitations, Google sign-in).
The server periodically downloads class and teacher timetables from the API of the **Bakaláři** system (`/api/3/timetable/...`),
stores them in Postgres and serves them to the web app. The point: see the timetable of any class / teacher / room,
because public timetables in the Bakaláři UI don't work.

Details for each part are in `server/CLAUDE.md` and `web/CLAUDE.md`.

## Repo structure

| Path | Contents |
|---|---|
| `server/` | Backend: Kotlin, Ktor, Exposed, Flyway, Koin. Gradle module `:server`. |
| `server/src/migrator/` | Separate source set with the SQL migration generator (only a human runs it). |
| `web/` | Frontend: SvelteKit (SPA, adapter-static), Svelte, Tailwind, shadcn-svelte. pnpm. |
| `buildSrc/` | `.env` parser for the Gradle tasks `run` and `generateMigration`. |
| `db/` | `dev-db.mjs` for the local development Postgres Podman container (only a human runs it). |
| `bruno/` | Collection of HTTP requests for manual testing (Bruno). Don't edit. |
| `.github/workflows/` | CI for the server and the web. |
| `issues/` | Tasks for you. Workflow in `issues/README.md`. |

## Project state

- **Branches:** `master` supports multiple schools and is the only base branch. Don't merge or rebase branches; the human does that.
- **Unfinished features:** timetable changes (`change_type`, `change_description`) and lesson topics. Finish them only when the issue asks for it.
- **There are no tests.** Introduce a test framework only when the issue allows it.
- `***REMOVED***` in files in `bruno/` is a leftover from rewriting git history (removed tokens). Leave it alone.
  (The value `REMOVED` in the `ChangeType` enum and in migration `V4` is a legitimate kind of timetable change.)
- Don't run `!!bakaclassscan.py`. It is the author's manual script that brute-forces class IDs against the school's real server.

## Verification

The app can't be run here (no database, no `.env`, no access to Bakaláři or Google OAuth), so verification is static:

```bash
# Backend – compile main and the migrator (the first run downloads Gradle and dependencies, takes several minutes)
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain

# Web – once at the start
pnpm -C web install --frozen-lockfile
[ -f web/.env ] || cp web/.env.example web/.env    # dummy values only, needed for svelte-check

# Web
pnpm -C web check     # svelte-check + TypeScript
pnpm -C web lint      # prettier --check + eslint
pnpm -C web build     # production build (adapter-static)
```

Run them once, when your changes are done, and only for the parts your change touches. Read the whole output: some
errors and warnings show up even with a zero exit code. Known failures that fail on the base branch even without your
changes are listed in the issue under "Verification". If something fails that isn't listed there and doesn't concern
your changes, check on the base branch whether it was failing before. If it was, note it in the report and don't fix it unless it is part of the issue.

## Boundaries

- Don't run `./gradlew run`, `./gradlew :server:generateMigration`, `pnpm dev`, `db/dev-db.mjs` or anything with `podman`/`docker`.
  They need a database or access that isn't available here.
- Don't contact any real server (Bakaláři, Google, Cloudflare, production). Use the network only for the package registries:
  Google's Maven Central mirror (used because Maven Central answered Renovate with HTTP 429), Maven Central, the Gradle
  Plugin Portal, Gradle distributions and npm. Don't let Gradle download a JDK: if it tries, report it as an environment problem.
- Don't create or edit `.env`, `server/dev/config/schools.conf` or anything with tokens or passwords. Exception: `web/.env` copied from `web/.env.example`.
- Don't change existing `V*__*.sql` migrations, because they already run in production. Write a new migration only when the issue asks for it (see `server/CLAUDE.md`).
  The pre-commit hook blocks changes to existing migrations and commits of `VX__generated.sql`.
- Never edit `CHANGELOG.md`, unless an issue explicitly asks for it. The author writes it; propose lines in the report instead (see `issues/README.md`).
- Add, remove or update dependencies (`libs.versions.toml`, `package.json`, lockfile) only when the issue allows it.
- Change CI, `renovate.json5`, `Dockerfile` and build scripts only when they are the subject of the issue.
- Change only what the issue needs. No refactoring, renaming or reformatting of unrelated files.
  When you run into a problem outside the scope, note it in the report.

## General code rules

- Follow the style of the surrounding code. Before writing a new route / service / table, find an existing similar one and do the same.
- Libraries are on very new versions (see `gradle/libs.versions.toml` and `web/package.json`)
  and your knowledge of their APIs may be outdated. When unsure, find usages in the repo (`rg`) or look at the sources
  in the Gradle cache (`~/.gradle/caches/`) or `web/node_modules/`.
- **API contract:** server DTOs (`server/.../model/answer/`) and web types (`web/src/types/`) are maintained by hand and must match.
  JSON is in `snake_case`. When you change one, change the other.
- UI texts are in Czech: the web has no i18n yet, so it stays primarily Czech until an issue adds i18n. Identifiers and code comments are in English.

## Git

- Work on a branch `agent/<id>-<slug>` created from the branch the issue names (e.g. `agent/003-podman-db` from `master`).
  The hook rejects commits outside `agent/*` branches.
- Commit in logical steps, in the Conventional Commits format with a scope. The `commit-msg` hook checks the format:

  ```
  <type>(<scope>): <description in English, lowercase, no trailing period>

  <optional body: why>

  Issue: <id>
  ```

  Type: `feat`, `fix`, `refactor`, `perf`, `style`, `docs`, `chore`, `revert`.

  | Scope | When |
  |---|---|
  | `server` | anything in `server/` except build scripts (code, migrations, `application.conf`) |
  | `web` | anything in `web/` (code, ESLint, Prettier, Vite, `package.json`) |
  | `build` | Gradle: `*.gradle.kts`, `gradle/`, `buildSrc/`, wrapper; `server/Dockerfile`; `db/` |
  | `workflow` | CI/CD and automation: `.github/`, `renovate.json5` |
  | `agent` | agent instructions: `CLAUDE.md`, `.claude/`, `issues/` |

  Examples: `feat(server): add room timetable endpoint`, `fix(web): show error toast on failed login`,
  `docs(agent): add report to issue 001`. A change in more than one scope is split into several commits.
- Commit the updated issue file (status + report) separately as `docs(agent): ...`.
- Don't rewrite history (`rebase`, `reset --hard`, `push --force`, `commit --amend` on other people's commits) and don't push. The human manages the repo.

## Working on an issue and subagents

The workflow, statuses and report format are in `issues/README.md`.

You handle the issue yourself, from reading it to the report. The human picks the main session's model based on the issue's `model_hint`.
Subagents in `.claude/agents/`:

| Subagent | Model | When |
|---|---|---|
| `mechanic` | Haiku | Optional: a large mechanical batch (the same edit in many files, renaming, boilerplate following a pattern) that can be specified exactly in a few lines. |
| `reviewer` | Sonnet | Always, once at the end: an independent review of the diff against the issue. Edits nothing. |

- Do everything else directly. A subagent starts without your context and reads the same files again, so delegating
  only pays off for work that would take longer to do than to specify.
- A subagent sees neither the issue nor this conversation. Give it the exact files, the pattern, and what it must not change. It already has CLAUDE.md loaded.
- Check the `mechanic`'s output in the diff. Run the verification commands once, at the end of all the work.
- Run `reviewer` once. Fix its blocking findings and verify them yourself. Run it again only if the fix added
  new logic, and at most once. Whatever stays disputed goes into the report.

## Definition of Done

1. All acceptance criteria from the issue are met.
2. The issue's "Verification" passed, with no failures beyond the known failures on the base branch.
3. The diff contains only changes within the issue's scope, and `reviewer` had no blocking findings (or they are fixed, or described in the report).
4. The report in the issue is filled in, the status is set, and everything is committed on the agent branch.
