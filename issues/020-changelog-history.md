---
id: 020
title: "Write the changelog history from git"
status: review
base_branch: master
model_hint: sonnet
depends_on: [019]
---

## Context
019 added `CHANGELOG.md` and the `/changelog` page. Right now the file has only `v1.0.0`. Releases are git tags
`vX.Y.Z`. The build already warns about the tags that have no version in the changelog:
`git tags without a version in CHANGELOG.md: v1.1.1, v1.2.0, v2.0.0, v2.1.0, v2.2.0`.

This issue **explicitly asks you to edit `CHANGELOG.md`** (the exception allowed by the rule in `CLAUDE.md`). Write the
history of every tagged version, plus what has happened since the latest tag. The author goes through it afterwards,
deletes what he doesn't want and rewords the rest. So **write more rather than less**: a change you leave out is
lost, while one you include he can delete in a second.

Some known facts:
- `v1.0.0` (2026-09-09) is older than the repository: the first commit is from 2026-09-24. Its entry stays exactly as
  it is (`- feat: První verze Bacache.`).
- The root commit may contain code from before the repository existed. That code belongs to v1.0.0. Describe only
  what changed in later commits.
- The author used conventional commits from the start. Their messages are a hint, not the truth.

Read before you start:
- `CHANGELOG.md`
- The format rules in `web/vite/changelog.ts` (or 019's design 1): the prefixes, the allowed markdown, one level of
  nested bullets
- `issues/*.md`: the context and reports of 001–019, as background for the recent history. They describe intent;
  the diff shows what actually landed.

## Goal
`CHANGELOG.md` contains every tagged version and an `[Unreleased]` section with the changes since the latest tag. Each
change is described from what the diff actually did, in user-facing Czech. The build has no "tags without a version"
warning.

## Scope
- `CHANGELOG.md`
- This issue file (report)

## Out of scope
- Any code change, including the changelog plugin and the page. If the format can't express something, say so in the
  report.
- Creating, moving or deleting git tags.
- Inventing a version number for the unreleased changes.

## Design / decisions

**1. Versions and ranges.**
- List all tags with their dates: `git for-each-ref --sort=creatordate --format='%(refname:short) %(creatordate:short)' refs/tags`.
  Take every `vX.Y.Z` tag, including ones that aren't on `master`'s first-parent line. If such a tag exists (for
  example `v1.1.0`), say in the report where it points.
- A version's changes are the range from the previous tag to its own tag. For the first tag, the range starts at the
  root commit, but you describe only what changed after the root commit (see Context).
- Changes after the latest tag up to `master`'s HEAD go into `## [Unreleased]`.
- The heading is `## vX.Y.Z - YYYY-MM-DD`, with the tag's date. Versions go newest first, `[Unreleased]` on top,
  `v1.0.0` last.

**2. Read the diffs, not just the messages.**
- For every range, go through the commits (`git log --reverse <prev>..<tag>`) **and their diffs**
  (`git show <commit>`; for large ranges, start with `git diff --stat <prev>..<tag>`, then read the relevant files).
- Describe what the change does for the user, based on the code. A commit called `fix: …` may add a feature, a
  `refactor` may change behaviour, and a feature may be spread over several commits. Merge those into one entry.
- If you aren't sure whether something is user-visible or what exactly it changed, still write the entry, and list it
  in the report under "Uncertain" with the commit hash.

**3. What to include and how to write it.**
- Czech, written for students and teachers, not for developers. Use the tone of the proposals in 019's report:
  `- feat: **Rozvrhy místností.** V nabídce vyberte „Místnost“ a uvidíte obsazení učebny.` Use a bold lead-in for
  bigger features, and a plain sentence for small changes.
- Use all prefixes: `feat`, `fix`, `rework`, `perf`, `security`, `internal`. Internal changes (CI, agent docs, build
  tooling, refactors without visible effect, the dev database script) are **included** as `internal`. The page hides
  them by default, so don't save on them.
- `###` subsections by topic where a version has several areas. Keep the names consistent across versions, e.g.
  `Rozvrh`, `Přihlášení a účty`, `Školy`, `Vzhled`, `Server`, `Vývoj`. Small versions don't need subsections.
- Use nested bullets for the details of a bigger change (one level only).
- An optional `>` summary under a version heading for versions with a clear theme (e.g. multischool, the redesign).
  Write one sentence.

**4. What to leave out.**
- **Dependency updates** (Renovate PRs, version bumps of libraries, Gradle, Node, actions), and specific version
  numbers of tools or libraries anywhere in the text. Bigger technical moves (e.g. a new major framework, JDK 25) may
  be one short `internal` line without the version number.
- Secrets, tokens, URLs of internal or Bakaláři endpoints, server or infrastructure details, names and e-mails of real
  people.
- For `security` fixes: the general effect only (`Opravena chyba, kvůli které…`), never how to exploit it.
- Commits that only touch `issues/` (the issue files themselves). The work they describe is in other commits.

**5. Check.**
- `pnpm -C web build` passes and no longer prints the "tags without a version" warning.
- Read the result once as a user: no developer jargon outside `internal`, no duplicates across versions.

## Acceptance criteria
- [ ] Every `vX.Y.Z` tag has a version in `CHANGELOG.md` with the tag's date, newest first. `v1.0.0` is unchanged.
- [ ] `[Unreleased]` contains the changes since the latest tag.
- [ ] Entries describe what the diffs did, in user-facing Czech, with correct prefixes. Internal changes are included as
      `internal`.
- [ ] No dependency updates, no tool or library version numbers, no secrets, endpoints, infrastructure details or
      personal data.
- [ ] `pnpm -C web build` passes without the missing-version warning.
- [ ] The report lists the commit range of each version and the uncertain entries.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: none, except the build warning `git tags without a version in CHANGELOG.md: …`, which
this issue removes.

The human then reads the whole changelog, deletes and rewords entries, and checks `/changelog` in the browser.

## Report

**Result:** done
**Branch:** agent/020-changelog-history (commits: see `git log master..agent/020-changelog-history`)

At the human's request, `CHANGELOG.md` is **left uncommitted and unstaged** in the working tree so that he can edit it
before committing. Only this issue file is committed.

### What I did
- Went through all six ranges commit by commit (`git log --reverse`, `git show`, `git diff --stat`), plus the reports of
  issues 001–019 for intent, and wrote [`CHANGELOG.md`](../CHANGELOG.md):
  - `[Unreleased]`: the changelog page, the "what's new" / new build toasts, the build line in the footer (+ internal).
  - `v2.2.0`, `v2.1.0`, `v2.0.0`, `v1.2.0`, `v1.1.1` with the tag dates, newest first; `v1.0.0` unchanged.
  - `>` summaries for v2.2.0 (redesign) and v2.0.0 (multischool). `###` sections (`Rozvrh`, `Vzhled`,
    `Přihlášení a účty`, `Školy`, `Server`, `Vývoj`) where a version has several areas; the small versions have none.
  - Features spread over many commits are merged into one entry with nested bullets (e.g. the parallel-lesson deck:
    issues 015 rev. 1, rev. 2, follow-ups 1–4, 017, 018 are one entry; the stack tile of rev. 1 never reached a tag, so
    it isn't mentioned).

### Versions
| Version | Date | Range | Commits | Notes |
|---|---|---|---|---|
| [Unreleased] | – | `v2.2.0..master` (77deee6) | 17 | Issue 019. |
| v2.2.0 | 2026-12-20 | `v2.1.0..v2.2.0` (2be71b8) | 78 (1 merge) | Issues 014–018 and 016, plus ae17b3d (Google token clock skew). |
| v2.1.0 | 2026-12-15 | `v2.0.0..v2.1.0` (99e57f0) | 15 (1 merge) | Issue 013 (rooms). |
| v2.0.0 | 2026-12-15 | `v1.2.0..v2.0.0` (a1f91bb) | 83 (7 merges) | Multischool (issues 001–012), squashed on master as 167dc90 with the branch merged in. |
| v1.2.0 | 2026-10-03 | `v1.1.1..v1.2.0` (50a23a3) | 9 | Teacher timetables. |
| v1.1.1 | 2026-09-24 | `d24e71b..v1.1.1` (e0296d1) | 16 | Range starts at the root commit d24e71b (its contents belong to v1.0.0). |
| v1.0.0 | 2026-09-09 | – | – | Before the repository; entry unchanged. |

- All tags are lightweight and all lie on `master`'s first-parent line. There is no tag off `master` and no `v1.1.0` tag.
  The root commit d24e71b is titled `v1.1.0`; it is the import of the pre-repository code, so I treated it as the base
  of v1.1.1 and didn't describe it.

### Verification
- `pnpm -C web check` → 0 errors, 0 warnings
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK, no `git tags without a version in CHANGELOG.md` warning and no other changelog warning
- reviewer → no blocking findings. Applied its suggestions: wording of the half-height lesson entry in v1.2.0 (the
  meaning was reversed), the touch-drag fix moved from `Vzhled` to `Rozvrh` in v2.2.0, the `[Unreleased]` subsection
  renamed to `Changelog`. Not applied, left for the author: it notes the `internal` lines about Renovate + the Maven
  mirror and about Podman (v2.0.0) as infrastructure-ish detail that may be deleted.

### Decisions
- Left out: Renovate / dependency bumps, the pnpm / Gradle / Flyway / JDK version numbers (JDK 25 is one `internal` line
  without the number), prettier reformat commits, the removal of a token from `bruno/` (a49ddd0, secret handling),
  commits touching only `issues/`, version bump commits.
- `Google Maven mirror` and `Renovate` are mentioned by role only (one `internal` line), without URLs.
- Multischool configuration is described as "konfigurační soubor serveru", without file names, paths or env variables.
- The SameSite / Secure cookie change in v1.1.1 is `security`, described by effect only. The per-school access checks in
  v2.0.0 are a separate `security` line next to the multischool `feat`.
- Changes made and refined inside one version (e.g. the arrow direction of the deck pager flipped three times in v2.2.0)
  are described only in their final state.

### Not verified
- Everything is from reading diffs; nothing ran. The human checks `/changelog` in the browser.

### Uncertain
- `53f8897` (v1.1.1): prerender off + `fallback: 'index.html'`. I wrote "pages open directly from a link / after a
  reload without an error"; that is the usual effect of an SPA fallback, but I can't confirm what was broken before.
- `760eaad` (v1.1.1): the connection check on the login page. Visible only when the server is down.
- `9ba42eb` (v1.1.1): overlapping lessons of the same groups go to separate parallel rows instead of one row. Server
  logic; I described the visible effect as "no longer drawn over each other".
- `e6a8da9` (v1.2.0) commented out the daily permanent timetable sync; `Application.kt` in v2.0.0 turns it back on. The
  web doesn't show permanent timetables, so it may be invisible to users. Written as `internal` in v1.2.0 and `fix` in
  v2.0.0; both could go.
- `d411af1` (v1.2.0): merging entities that Bakaláři sends with and without a name. I believe it made the teacher sync
  stop failing, but it is a guess from the code.
- `b476365` (v1.2.0) removed the forced logout when the stored version differed. Written as a `fix`; it may have been
  intended only as cleanup.
- `5d393ad` (v1.2.0): order by end time as a tie-breaker. Effect on the layout is small; written as a `fix`.
- `0e9459f` (v2.2.0): "Pevné měřítko času". The px-per-minute clamp; my wording of the visible effect may be off.
- `08eafcd` (v2.0.0): picking the requested class from a response with several classes. Probably invisible unless it
  had failed before.
- `ae17b3d` (v2.2.0): 300 s leeway for the Google ID token. I described it as "login could fail when clocks differed".

### Questions / notes
- The changelog format can express everything I needed.
- The tags are lightweight, so the dates are the tagged commits' dates (`creatordate`), which match the issue's list.
