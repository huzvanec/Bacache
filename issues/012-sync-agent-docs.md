---
id: 012
title: Bring the agent docs up to date after the multi-school merge and dependency updates
status: review
base_branch: master
model_hint: sonnet
depends_on: []
---

## Context
The agent docs were last updated in `e83a83e`. Since then:

- `167dc90` merged `multischool` into `master` (v2.0.0). `multischool` is fully merged and is no longer a working branch.
- Renovate updated the toolchain and libraries (`e2c2263`, `65bc9bb`, `4762416`, `dbc27cf`) and `9d9ebc2` moved the JVM
  toolchain to 25. The version numbers in the docs are stale again, and they will be after every Renovate run.
- `0ad4d7f`, `db10900`, `22dfbca`: Gradle and Renovate now resolve Maven artifacts from Google's Maven Central mirror
  (`maven-central.storage-download.googleapis.com`), because Maven Central kept answering Renovate with HTTP 429.
- `204d413`: Flyway replaces `${...}` placeholders everywhere in a migration, even in SQL comments.

The stale lines:

| File | Line | Problem |
|---|---|---|
| `CLAUDE.md` | 16, 73 | Library versions (`Svelte 5, Tailwind 4`, `Kotlin 2.4, Ktor 3.5, …`) |
| `CLAUDE.md` | 25–26 | Branches: `master` single-school, `multischool` in progress |
| `CLAUDE.md` | Boundaries | "Use the network only for the Maven/npm registries": doesn't mention the Google mirror |
| `server/CLAUDE.md` | 12–17 | Versions column (Kotlin 2.4 / JVM 21, Ktor 3.5, Flyway 12, kotlinx.serialization 1.11) |
| `server/CLAUDE.md` | 30 | `model/config/` "(`multischool` branch only)" |
| `server/CLAUDE.md` | 58 | `${legacy...}` placeholders; no warning that comments are expanded too |
| `server/CLAUDE.md` | 63, 66 | `master` vs `multischool` split (`service/sync/SyncerService.kt`, `BAKALARI_CLASS_IDS`) |
| `issues/_TEMPLATE.md` | 5 | `base_branch: master     # master \| multischool` |

`web/CLAUDE.md` has no `multischool` mentions; only its version column is in scope.

Read the three `CLAUDE.md` files, `issues/_TEMPLATE.md`, `gradle/libs.versions.toml`, `web/package.json`, `.claude/agents/*.md`.

## Goal
The agent docs describe the current `master` and contain nothing about `multischool`. Exact version numbers are no
longer copied into the docs. The docs get shorter or stay the same length. They don't grow.

## Scope
- `CLAUDE.md`, `server/CLAUDE.md`, `web/CLAUDE.md`
- `.claude/agents/*.md`, only if they contain `multischool` or version numbers
- `issues/_TEMPLATE.md`
- This issue file (report)

## Out of scope
- Old issues 003–011. Their `base_branch: multischool` is history.
- `issues/README.md`. `base_branch` stays a field, so the workflow text is still correct.
- Rewording, restructuring or "improving" lines that aren't stale. No new sections.
- Anything outside the docs: code, build scripts, CI, hooks, dependencies.

## Design / decisions
The docs follow https://claude.dev/blog/unhobbling-agent-harnesses: remove outdated rules instead of patching them,
don't write down facts the agent can look up itself, and give a reason for each rule that stays when the reason isn't
obvious. Don't add emphasis (IMPORTANT, MUST) or step lists.

1. **Versions.** The source of truth is `gradle/libs.versions.toml` and `web/package.json`. The docs don't repeat exact
   versions.
   - Root `CLAUDE.md` mentions no version numbers. Line 73 keeps its point (libraries are newer than your training data,
     so check usages in the repo and the sources) and refers to those two files instead of listing versions.
     Line 16 loses `Svelte 5, Tailwind 4`.
   - The stack tables in `server/CLAUDE.md` and `web/CLAUDE.md` keep a version only where the "Watch out for" column
     depends on it (e.g. Exposed 1.x packages, Svelte 5 runes, Tailwind 4 config, ky 2 `prefix`, ESLint 10 flat config).
     Use the major version only. Anywhere else, drop the number or the column.
   - JVM: the server builds on JDK 25, and the environment already has it. State this once, without foojay.
2. **No JDK downloads.** Agents use the JDK that is installed. In the Boundaries network rule, don't allow the foojay /
   toolchain download. If Gradle tries to provision a JDK, that's an environment problem: report it (`blocked`), don't
   work around it.
3. **Maven mirror.** One short clause in the root Boundaries network rule: Gradle resolves from Google's Maven Central
   mirror (Maven Central rate-limited Renovate with HTTP 429), plus the Gradle Plugin Portal and Gradle distributions.
   npm stays.
4. **Branches.** Replace the root "Branches" bullet with one sentence: `master` is the only base branch and supports
   multiple schools. Keep "Don't merge or rebase branches; the human does that." Don't mention `multischool`.
   Template line 5 becomes `base_branch: master`, with no alternatives in the comment.
5. **`server/CLAUDE.md` multischool leftovers:**
   - Line 30: drop the parenthesis.
   - Line 63: `service/Syncer.kt` only.
   - Line 66: class IDs are configured in `schools.conf` (`bakalari.class_ids`). The reason they are configured by hand
     stays.
6. **Flyway placeholders** (line 58): name the real placeholders (`${legacySchoolName}`, `${legacyBakalariUrl}`,
   `${legacyBakalariFirstRefreshToken}`). Add in the same line that Flyway expands `${` even in comments, so a
   migration must not contain `${` except for a real placeholder. That's the only new rule; it has already broken a
   migration once.
7. **School access (`hasSchoolAccess`, 404 "School not found").** Don't add it. Routes are written by copying an
   existing similar route (root "General code rules"), and every school-scoped route in `routing/` already shows the
   pattern.
8. **Services** stay `class XService(...) : Service`. Leave that line alone.

## Acceptance criteria
- [ ] `rg -n -i 'multischool|SyncerService|BAKALARI_CLASS_IDS|single-school' CLAUDE.md server/CLAUDE.md web/CLAUDE.md .claude issues/_TEMPLATE.md issues/README.md` finds nothing.
- [ ] Root `CLAUDE.md` contains no library or JDK version numbers. The stack tables contain at most one major version
      per library, and only where it explains the "Watch out for" column.
- [ ] Every remaining version, path, class and function in the edited files matches `master`.
- [ ] The network rule names the Google Maven mirror (with the 429 reason), Maven Central, the Gradle Plugin Portal,
      Gradle distributions and npm. It does not allow JDK downloads.
- [ ] The placeholder line names the three placeholders and warns about `${` in comments.
- [ ] No other rules are added. `git diff --stat` shows the docs shrinking or staying about the same size.
- [ ] Only files from "Scope" are changed.

## Verification
```bash
git diff --stat master...HEAD
rg -n -i 'multischool|SyncerService|BAKALARI_CLASS_IDS|single-school' CLAUDE.md server/CLAUDE.md web/CLAUDE.md .claude issues/_TEMPLATE.md issues/README.md
```
Docs only: no Gradle / pnpm runs needed.
Known failures on base branch: –

## Report

**Result:** done
**Branch:** agent/012-sync-agent-docs (commits: a4b7ff2)

### What I did
- [CLAUDE.md](../CLAUDE.md):
  - The Branches bullet is now one sentence (`master` is multi-school and the only base branch).
  - Removed the versions from the repo table and the "very new versions" line. It now points to `gradle/libs.versions.toml` and `web/package.json`.
  - The network rule names the Google Maven mirror (with the 429 reason), Maven Central, the Gradle Plugin Portal, Gradle distributions and npm, and forbids JDK downloads.
- [server/CLAUDE.md](../server/CLAUDE.md):
  - Dropped the Version column. Kept `Exposed 1.x` and `Kotlin (JVM 25)` as the single JDK statement.
  - Removed the `multischool` / old-`master` remarks (`model/config/`, `Syncer.kt`, class IDs now in `schools.conf` → `bakalari.class_ids`).
  - Named the three Flyway placeholders and added the warning about `${` in comments.
- [web/CLAUDE.md](../web/CLAUDE.md): dropped the Version column. Kept majors only where the "Watch out for" column depends on them (Svelte 5, Tailwind CSS 4, ky 2).
- [issues/_TEMPLATE.md](_TEMPLATE.md): `base_branch: master`, no alternatives.
- `.claude/agents/*.md` had no `multischool` or version mentions. I didn't change them.

### Verification
- `rg -n -i 'multischool|SyncerService|BAKALARI_CLASS_IDS|single-school' …` → no matches.
- `git diff --stat` → docs +28 / −27 lines, about the same size.
- No Gradle or pnpm runs, because the change is docs only.
- reviewer → no blocking findings.

### Decisions
- The headings "Stack and versions" in the server and web docs stay. Renaming them wasn't required.
- The JDK rule says "report it as an environment problem" rather than naming the `blocked` status. `issues/README.md` already maps environment problems to `blocked`.
- Not added: `hasSchoolAccess` / 404 (decision 7 of the issue). The services rule is untouched (decision 8).

### Not verified
- –

### Questions / notes
- The reviewer pointed out that the `JVM 25` in `server/CLAUDE.md` will go stale on the next toolchain bump. That is how the issue designed it. If you'd rather avoid that, it could point to `server/build.gradle.kts` instead.
- Outside the scope, not fixed:
  - The git hooks would reject the author's own commit formats (`fix(migration)`, commits with no scope).
  - CI checks differ from the root "Verification" section: `compile-server.yml` doesn't compile the migrator, and `check-web.yml` installs without `--frozen-lockfile` and doesn't run `build`.
