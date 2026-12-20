---
id: 019
title: "Changelog page, build info in the footer, \"what's new\" notice, new-build detection"
status: review
base_branch: master
model_hint: sonnet
depends_on: []
---

## Context
Bacache gets a user-facing changelog. The author writes it by hand in **one markdown file, `CHANGELOG.md` in the repo
root**, and the web shows it on its own page. The page shows only what the author wrote. The initial content (history
from the git tags) is the next issue (020). This issue builds the machinery and the page, with a minimal real file.

Releases are git tags `vX.Y.Z` on `master`. The build always has `.git` and `CHANGELOG.md` available. CI (`check-web.yml`) runs on a shallow, detached checkout.

The file lives outside `web/`. `web/` has its own `pnpm-workspace.yaml`, so the Vite dev server treats `web/` as the
boundary of what it may read. The author approved an explicit exception for this one file.

`web/src/routes/+layout.svelte` has a forgotten `VERSION = '1.1'` that it writes to `localStorage.v` and that nothing
reads. This issue replaces it.

Read before you start:
- `web/vite.config.ts`, `web/svelte.config.js`, `web/src/app.d.ts`, `web/eslint.config.js`
- `web/src/routes/+layout.svelte`
- `web/src/lib/components/footer/footer.svelte`
- `web/src/lib/components/user-menu/user-menu.svelte`
- `web/src/lib/components/header/header.svelte`
- `web/src/routes/timetable/+page.svelte`, for the top `Drawer` pattern from 016 and the `isLg` `MediaQuery`
- `.github/workflows/check-web.yml`
- `issues/README.md` ("Report format")
- The Vite docs on plugins and virtual modules
- The `marked` docs on the lexer (`marked.lexer`, token types)

## Goal
- The author edits `CHANGELOG.md`. The web shows it on `/changelog`, a broken file fails the build with a clear message,
  and returning users are told about a new version.
- The footer shows exactly which build is running.
- A user who keeps the app open across a deploy is offered a reload.

## Scope
- New `CHANGELOG.md` (repo root), with the minimal content from design 1 only
- New `web/vite/changelog.ts` (the Vite plugin) and `web/vite/build-info.js`
- `web/vite.config.ts`, `web/svelte.config.js`, `web/src/app.d.ts` (types for the virtual module and the build info)
- New `web/src/routes/changelog/+page.svelte` and new components in `web/src/lib/components/changelog/`
- New `web/src/lib/changelog-seen.svelte.ts`
- `web/src/routes/+layout.svelte`, `web/src/lib/components/footer/footer.svelte`, `web/src/lib/components/user-menu/user-menu.svelte`
- Generated shadcn components: `badge`, `switch` (`web/src/lib/components/ui/`), `web/package.json`, `web/pnpm-lock.yaml` (`marked` as a dev dependency)
- `.github/workflows/check-web.yml`
- Root `CLAUDE.md` and `issues/README.md`, only the changelog rule from design 8
- This issue file (report)

## Out of scope
- Writing changelog content beyond design 1 (that is 020).
- Server, API.
- nginx configuration (it isn't in the repo; the human sets the cache headers, see design 10).
- Search, filtering by type (apart from the "internal" switch), RSS.

## Design / decisions

### 1. `CHANGELOG.md` format

```markdown
# Changelog

## [Unreleased]

## v1.1.0 - 2026-11-02

> An optional summary of the version (blockquote, at most one, right after the heading).

### Optional subsection (a topic chosen by the author)
- feat: **Rozvrhy místností.** Text of the change, may use *emphasis*, **strong**, `code` and [links](https://…).
  - A nested bullet belongs to the change above and has no prefix.
- fix: Another change.

## v1.0.0 - 2026-09-01
- feat: První verze Bacache.
```

- `# Changelog` is the first line.
- `## [Unreleased]` is optional and may only come first.
- A version heading is `## v<MAJOR>.<MINOR>.<PATCH> - <YYYY-MM-DD>`. Accept a plain hyphen or an en dash `–` as the
  separator. The `v` is mandatory, so the heading matches the git tag.
- Versions are shown **in file order**. Don't sort them. The first non-Unreleased version is the latest.
- Inside a version: at most one blockquote (the summary, only directly under the heading), `### ` subsections, and
  bullet lists. Changes before the first `###` belong to an unnamed section.
- Every top-level list item starts with a type prefix `<type>: `:

| Prefix | Czech label | Lucide icon |
|---|---|---|
| `feat` | Nové | `StarPlusIcon` |
| `fix` | Oprava | `BugOffIcon` |
| `rework` | Přepracováno | `IterationCcwIcon` |
| `perf` | Rychlost | `GaugeIcon` |
| `security` | Bezpečnost | `ShieldCheckIcon` |
| `internal` | Interní | `WrenchIcon` |

- Nested list items have no prefix. Supported inline markdown: text, `**strong**`, `*em*`, `` `code` ``, links,
  line breaks.
- Anything else is a build error: tables, code blocks, images, raw HTML, other heading levels, a paragraph outside a
  blockquote, a missing or unknown prefix, a malformed version heading, a duplicate version, or `[Unreleased]` not
  first.

The minimal content committed in this issue is `# Changelog`, an empty `## [Unreleased]` and
`## v1.0.0 - <date of the tag v1.0.0, or of the first commit if there is no such tag>` with `- feat: První verze Bacache.`
Test the parser with your own throwaway files outside the repo, not by committing test content.

### 2. The Vite plugin `web/vite/changelog.ts` (virtual module `virtual:changelog`)
- It resolves and loads the module id `virtual:changelog` (with the usual `\0` prefix for the resolved id). In `load` it
  reads `../CHANGELOG.md` relative to `web/`, runs `marked.lexer()` on it, validates it (design 1) and returns
  `export default <JSON>` with the structure below. `marked` runs only in Node and must not end up in the client bundle.
- Errors are thrown with `this.error(...)` and name the file and line. Compute the line from the token's position:
  sum the `raw` lengths of the preceding tokens. **All build-tooling messages, errors and warnings, are in English**,
  e.g. `CHANGELOG.md:42: unknown change type "feta" (expected one of: feat, fix, rework, perf, security, internal)`.
- `this.addWatchFile()` on the changelog, so editing it reloads the dev server's module.
- `[Unreleased]` is included only in dev (`command === 'serve'`) and is marked `unreleased: true`. In a build it is
  dropped.
- In `vite.config.ts`, add `server.fs.allow` for exactly `../CHANGELOG.md`, keeping Vite's default allow list
  (`searchForWorkspaceRoot(process.cwd())`). The plugin reads the file from Node, so the allow entry is a safety net for
  dev. Keep it and note in the report whether it was needed.

Emitted structure (declare it in `app.d.ts` with `declare module 'virtual:changelog'`):

```ts
type ChangeType = 'feat' | 'fix' | 'rework' | 'perf' | 'security' | 'internal';
type Inline =
	| { type: 'text'; text: string }
	| { type: 'strong' | 'em'; children: Inline[] }
	| { type: 'code'; text: string }
	| { type: 'link'; href: string; children: Inline[] }
	| { type: 'br' };
interface Change { type: ChangeType; content: Inline[]; children: Inline[][] } // nested bullets, one level
interface Section { title: Inline[] | null; changes: Change[] }
interface Version { version: string; date: string | null; unreleased: boolean; summary: Inline[] | null; sections: Section[] }
declare const changelog: Version[]; // file order
export default changelog;
```

One level of nested bullets is enough. Deeper nesting is an error.

### 3. Build info, `web/vite/build-info.js`
- Plain ESM JavaScript with JSDoc types, because `svelte.config.js` imports it too (design 10) and Node loads
  `svelte.config.js` without a TypeScript loader. It exports a function that computes the info once and caches it.
- Called from `vite.config.ts`. `vite.config.ts` runs in Node every time Vite starts, in dev and in a build,
  so this needs no script in `package.json`. It runs git with `execFileSync` (no shell) from the repo root:
  - commit: `git rev-parse --short HEAD`
  - branch: `git rev-parse --abbrev-ref HEAD`; when that is `HEAD` (detached, CI), use `process.env.GITHUB_REF_NAME`
  - tag: `git describe --tags --exact-match HEAD`; a failure means "not tagged"
  - dirty: `git status --porcelain` is not empty
- When git fails or is missing, use `unknown` for the commit and branch and warn once in English.
- It is exposed through `define` as a global `__BUILD_INFO__: { branch: string; commit: string; tag: string | null; dirty: boolean }`
  (declared in `app.d.ts`).
- **Consistency warning (English, not an error):** if HEAD has a tag `vX.Y.Z` and the first released version in
  `CHANGELOG.md` differs, warn during the build, e.g.
  `HEAD is tagged v2.2.0 but the latest version in CHANGELOG.md is v2.1.0`. Put the check where both values are
  available (the plugin can import the build info).

### 4. Footer
- The `B` is bigger than now. Keep its style.
- Under the copyright, in a smaller muted mono font: `Bacache/<branch>@<commit>` + ` [<tag>]` when tagged, e.g.
  `Bacache/master@2be71b8 [v2.2.0]`. The line links to `/changelog`.
- When `dirty`, an orange `DIRTY` badge (shadcn `Badge`) follows the line, in the same style as `LATEST` but orange.

### 5. `/changelog` page
- Public (no login needed), with the usual `Header` and `Footer`. Title `Changelog`.
- **A single feed of all versions** in file order. Each version has:
  - a heading `v2.2.0`,
  - the date in Czech format (`20. 12. 2026`),
  - a green `LATEST` badge on the latest version (`Badge`). Dev-only `[Unreleased]` gets a muted `UNRELEASED` badge.
  - the summary blockquote rendered as a highlighted note,
  - the sections with an optional `###` title,
  - the changes: each is a row with the type icon on the left (colored per type; pick calm colors, keep `internal`
    muted) with an `aria-label` / tooltip of the Czech label, the inline content, and the nested bullets below it.
- Render the `Inline` structure with a small recursive component. No `{@html}` anywhere. Links get
  `rel="external noopener" target="_blank"`.
- **Internal changes:** a shadcn `Switch` `Zobrazit interní změny`, off by default, persisted in `localStorage`
  (`changelog-internal`). When off, `internal` changes are hidden. A section left empty is hidden. A version left
  empty shows a muted `Pouze interní změny.`
- **Desktop (`lg` up):** a sticky left column with the list of versions (heading, date, `LATEST` badge). The version
  currently in view is highlighted (scrollspy via `IntersectionObserver`). Clicking one scrolls to it smoothly.
- **Mobile:** the same feed. Each version heading is sticky while its version is in view. A sticky bar under the
  header shows the version currently in view as a button (`Verze v2.2.0`, `ChevronDownIcon`) and opens a top `Drawer`
  with the version list, the same pattern as the timetable picker from 016. Choosing a version closes the drawer and
  scrolls to it.
- **Deep links:** each version has the anchor id `v2.2.0`, and `/changelog#v2.2.0` scrolls to it on load. Scrolling or
  choosing a version updates the hash with `replaceState`, so it doesn't add history entries.

### 6. "What's new": `src/lib/changelog-seen.svelte.ts`
- Remove the `VERSION` constant and its `onMount` from `+layout.svelte`.
- Use these keys:
  - `localStorage.v`: the latest version whose changelog the user has opened. Old values like `1.1` simply count as
    "older".
  - `localStorage['v-toast']`: the latest version a toast was shown for.
- On app start, with `latest` = the first released version:
  - No `v` at all (a new user): set both keys to `latest` silently.
  - `v !== latest`: the changelog is **unseen**. If also `v-toast !== latest`, show the toast once and set `v-toast`.
- **Unseen state:** a green dot on the profile avatar in `UserMenu`, and a green dot next to the `Changelog` menu item.
  Both disappear as soon as the user opens `/changelog`, from any link, because the page sets `v = latest` on mount.
  Make the state reactive so the dots disappear without a reload.
- **Toast:** through the shadcn `Toaster` wrapper that is already mounted in `+layout.svelte` (`toast` from
  `svelte-sonner`): `Bacache v2.2.0 je tady.`, description `Podívejte se, co je nového.`, an action `Changelog` that
  navigates to `/changelog`, 5 s, at the **bottom** (`bottom-center`) so it doesn't cover the top menu. Other toasts keep
  their current position. Check in `node_modules/svelte-sonner` how to position a single toast. If it can't be done per
  toast, use a second shadcn `Toaster` instance and say so in the report.

### 7. Menu
- In `UserMenu` (logged in), after `Můj profil`, a new group with the label `Bacache` (`DropdownMenu.Group` +
  `DropdownMenu.Label`) holding the item `Changelog` (link to `/changelog`, with the unseen dot).

### 8. Process: the agent never writes the changelog
- Add to root `CLAUDE.md` (boundaries): never edit `CHANGELOG.md`, unless an issue explicitly asks for it.
- Add to `issues/README.md` ("Report format"): an optional section after "Questions / notes":
  ```markdown
  ### Changelog proposal
  - feat: … (user-facing Czech lines in the CHANGELOG.md format; only changes users notice, `internal` sparingly)
  ```
- In this issue, `CHANGELOG.md` is created with the content from design 1 (the issue asks for it).

### 9. Tooling
- Add the shadcn components with the CLI in `web/`: `pnpm dlx shadcn-svelte@latest add badge switch -y`. `-y` doesn't
  silence the per-file "overwrite?" prompts for existing dependencies. Answer every one with **no**: existing
  components must stay unchanged. After that, run `pnpm exec prettier --write src/lib/components/ui`.
- `pnpm -C web add -D marked`.
- `check-web.yml`:
  - add `CHANGELOG.md` to `paths`;
  - add a `pnpm -C web build` step after lint, so a broken changelog fails CI;
  - set `fetch-depth: 0` on the checkout so the tags and the build info are real.

### 10. New-build detection (`kit.version`)
SvelteKit already writes `_app/version.json` on every build, adapter-static included. When a client-side navigation
fails because the chunks of the old build are gone, it compares versions and falls back to a full page load. This
issue makes the version meaningful and lets open pages notice a deploy.
- **`kit.version.name`** in `svelte.config.js`, from `build-info.js`:
  - a clean build uses the commit hash, e.g. `2be71b8`;
  - a dirty build uses the hash, `-dirty-` and the build timestamp, so two dirty builds of the same commit differ.
  Two clean builds of the same commit therefore have the same version (the default is the build timestamp).
- **`kit.version.pollInterval`**: 5 minutes (`300_000`).
- **Toast:** in `+layout.svelte`, when `updated.current` (from `$app/state`) becomes `true`, show once, through the
  shadcn `Toaster` and at the bottom like the "what's new" toast: `Je dostupná nová verze Bacache.` with the action
  `Obnovit` (`location.reload()`). It stays until dismissed (no timeout). After the reload, the "what's new" logic from
  design 6 takes over if the changelog got a new version.
- This doesn't apply in dev. Make sure nothing in dev shows the toast.
- In the report, under "Not verified", tell the human that nginx must serve `/_app/version.json` and `index.html` with
  `Cache-Control: no-cache`; otherwise polling sees a cached old version. `/_app/immutable/` can be cached long.

## Acceptance criteria
- [ ] `virtual:changelog` is produced by the plugin from `../CHANGELOG.md`. `marked` isn't in the client bundle.
      Editing the file reloads it in dev.
- [ ] Every format violation from design 1 fails `pnpm build` (and dev) with an English message naming
      `CHANGELOG.md:<line>`.
- [ ] `[Unreleased]` appears only in dev.
- [ ] `__BUILD_INFO__` is filled from git in `vite.config.ts` with no `package.json` script. The footer shows
      `Bacache/<branch>@<commit> [<tag>]` and an orange `DIRTY` badge when dirty, and the line links to `/changelog`.
      The `B` is bigger.
- [ ] A tagged HEAD whose tag differs from the latest changelog version produces an English build warning.
- [ ] `/changelog`:
  - shows the feed in file order, with `LATEST` in green, the type icons with Czech labels, the summary, sections and
    nested bullets, and no `{@html}`;
  - has the internal switch, persisted;
  - on desktop, a sticky version list with scrollspy;
  - on mobile, sticky version headings and the version drawer;
  - supports `#vX.Y.Z` deep links.
- [ ] The forgotten `VERSION` code is gone. `v` and `v-toast` work as in design 6. The green dots disappear when the
      changelog is opened. The toast appears once per version, at the bottom, for 5 s, through the shadcn `Toaster`.
- [ ] `UserMenu` has the `Bacache` group with `Changelog`.
- [ ] `CLAUDE.md` and `issues/README.md` contain the changelog rule and the report section.
- [ ] CI builds the web with full history.
- [ ] `kit.version.name` is the commit hash (with `-dirty-<timestamp>` for dirty builds), `pollInterval` is 5 min,
      and a detected new build shows the bottom `Obnovit` toast once. Nothing of it runs in dev.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

Also run a build with a deliberately broken throwaway copy of the changelog (outside the repo, or restore it
immediately) and put the error message in the report.

The human tests by hand afterwards:
- the page on desktop and on a phone;
- deep links;
- the internal switch;
- the dots and the toast: set `localStorage.v = '1.1'` and reload;
- a clean and a dirty build, and a tagged build;
- new-build detection: open the built app (e.g. `pnpm -C web preview`), rebuild with a different commit, wait for the
  poll (or lower the interval locally) and check the toast;
- the footer.

## Report

**Result:** done
**Branch:** agent/019-changelog (commits: e240cbb, 6f1185e, d0faa5f, fe9890a, 442e9e1, 182e259, b2ee1de, 45c2813, 53227ba, 61f1e30, bd7ac3a, 2d7dd4c, e614492, 7d414d1, 44f424d)

### What I did
- [`CHANGELOG.md`](../CHANGELOG.md): `# Changelog`, an empty `[Unreleased]`, `v1.0.0 - 2026-09-09`. There is no tag `v1.0.0` and the first commit (d24e71b) is from 2026-09-24, so the date came from the human.
- [`web/vite/changelog.ts`](../web/vite/changelog.ts): the plugin for `virtual:changelog`. It runs `marked.lexer()` and validates every rule from design 1. It counts lines from the `raw` lengths and reports errors through `this.error` as `CHANGELOG.md:<line>: …`. It calls `addWatchFile`, includes `[Unreleased]` only for `serve`, and does the tag/changelog consistency warning.
- [`web/vite/build-info.js`](../web/vite/build-info.js): reads the git info with `execFileSync`, cached. It also gives `getBuildVersion()` for `kit.version.name`: the hash, `<hash>-dirty-<timestamp>` for dirty builds, `unknown-<timestamp>` when git fails.
- `vite.config.ts`: the plugin, `define.__BUILD_INFO__`, and `server.fs.allow` = the default `searchForWorkspaceRoot(process.cwd())` + the changelog's absolute path.
- `svelte.config.js`: `kit.version` (`name`, `pollInterval: 300_000`).
- `app.d.ts`: types for `__BUILD_INFO__` and `declare module 'virtual:changelog'`.
- `/changelog` ([page](../web/src/routes/changelog/+page.svelte), components in [`components/changelog/`](../web/src/lib/components/changelog/)):
  - the feed in file order, with `LATEST` / `UNRELEASED` badges;
  - type icons with `aria-label` + `title`, the summary, sections and nested bullets;
  - an `InlineContent` component (recursive, no `{@html}`, links `rel="external noopener" target="_blank"`);
  - the internal `Switch` (`localStorage['changelog-internal']`);
  - a sticky version list with `IntersectionObserver` scrollspy on `lg`;
  - on mobile, a sticky `Verze …` bar with a top `Drawer` and sticky version headings;
  - deep links `#vX.Y.Z`, and the hash updated with `replaceState`.
- [`changelog-seen.svelte.ts`](../web/src/lib/changelog-seen.svelte.ts): the `v` / `v-toast` logic and the reactive `unseen`. The forgotten `VERSION` is gone from `+layout.svelte`. The layout now shows the "what's new" toast and the new-build `Obnovit` toast (both `bottom-center`, through the existing `Toaster`).
- Footer: a bigger `B` (`text-5xl`), and a `Bacache/<branch>@<commit> [<tag>]` line that links to `/changelog`, with an orange `DIRTY` badge when dirty.
- `UserMenu`: a green dot on the avatar and a `Bacache` group with `Changelog` (plus a dot).
- Shadcn `badge` and `switch` came from the CLI; I answered `n` to every overwrite prompt. `marked` is a dev dependency.
- CI: `CHANGELOG.md` in `paths`, `fetch-depth: 0`, a `pnpm -C web build` step.
- The rules in `CLAUDE.md` and `issues/README.md`.
- An extension the human approved after the first review: commit links.
  - The plugin fills `commit` for every released version: the full hash of the commit its tag points to (`git rev-parse refs/tags/<v>^{commit}`), or null without a tag. `app.d.ts` has the new field.
  - On `/changelog`, the date is followed by a small dot, the 7-character hash and an `ExternalLinkIcon`, linking to `https://github.com/huzvanec/Bacache/tree/<full hash>`.
  - On phones, the heading is smaller and the date, dot and commit form one unit that wraps to its own line as a whole. The badge now comes right after the version name.
  - The once-per-process build warnings (English) also report: versions without a tag, `vX.Y.Z` tags merged into HEAD that have no version in `CHANGELOG.md`, and a shallow clone (instead of the other two).
- Footer: the `DIRTY` badge is sized to the build line (`h-4`, `text-[0.625rem]`), and from `md` up the line and the badge don't wrap.
- The v1.0.0 date is 2026-09-09, as given by the human.

### Verification
- `pnpm -C web check` → OK, 0 errors and 0 warnings. `pnpm -C web lint` → OK. `pnpm -C web build` → OK, with no warnings from our code.
- The parser, with throwaway inputs in the scratchpad (35 violations: table, code, image, HTML, other heading levels, a paragraph, prefix, heading, date, duplicate, `[Unreleased]`, blockquote, nesting, …). Each fails with the right line. A valid file with CRLF line endings gives the same result as with LF.
- A build in a throwaway clone with `- feta: x` appended → exit 1:
  `RolldownError: CHANGELOG.md:7: unknown change type "feta" (expected one of: feat, fix, rework, perf, security, internal)`
- A clone with a temporary tag `v9.9.9`, a detached HEAD and `GITHUB_REF_NAME=ci-branch` → the warning `[plugin bacache:changelog] HEAD is tagged v9.9.9 but the latest version in CHANGELOG.md is v1.0.0`, once. At first it printed twice, because SvelteKit loads the Vite config again for the second build; it is fixed (61f1e30). The bundle contains `branch:"ci-branch"`, `tag:"v9.9.9"`.
- A clean clone → `version.json` = `{"version":"45c2813"}`, the same value as in the bundle, `dirty:false`. The working tree (dirty) → `<hash>-dirty-<timestamp>`.
- `marked` isn't in the client bundle: grep of `build/_app` finds nothing. `[Unreleased]` isn't in the build.
- reviewer → no blocking findings. Its notes are under Decisions / Not verified.
- Commit links, in throwaway clones:
  - With a test changelog (v2.2.0 tagged, v2.1.5 untagged, v1.0.0 older than the history), v2.2.0 gets `2be71b8…`, the others null. The warnings name v2.1.5 and the tags missing from the changelog; v1.0.0 doesn't warn.
  - A shallow clone (`--depth 3`) gives only the shallow-clone warning.
- The real repo's build now warns `git tags without a version in CHANGELOG.md: v1.1.1, v1.2.0, v2.0.0, v2.1.0, v2.2.0`. That's intended until 020 adds the history.
- `check`, `lint`, `build` → OK after the extension. A second reviewer run on the extension → no blocking findings.

### Decisions
- `web/tsconfig.json` (outside the listed scope): `allowImportingTsExtensions: true`. Without the `.ts` extension in `import './vite/changelog.ts'`, Vite 8 warned in `check`/`build` that the import is incompatible with the future `configLoader: 'native'`. With the extension, TS needs this option.
- `app.d.ts` no longer has `declare global` / `export {}`. In a file that is a module, `declare module 'virtual:changelog'` would be an augmentation and would fail. `App` is now `declare namespace App` at the top level, with the same meaning.
- Commit hashes come from the git tags, not from `CHANGELOG.md`: a release commit can't contain its own hash, and the author has nothing extra to write.
- A version dated before the oldest root commit (v1.0.0) has no tag by nature, so it doesn't warn. Every newer version without a tag warns.
- The repository URL is a constant in `version-entry.svelte`, not `git remote` (forks and CI remotes differ).
- The tag checks are build warnings, not errors, so a missing tag never blocks a deploy.
- An HTML entity (`&nbsp;`, `&amp;`) is a build error: `marked` would leave it in the text literally and the page would show it as text.
- Also an error: a task item `- [ ]`, strikethrough, link definitions `[a]: …`, `---`, an empty summary, a summary with several paragraphs, an invalid date (`2026-02-30`), and a numbered list.
- `Pouze interní změny.` shows only when a version has changes and all of them are hidden. A version with no changes (e.g. an empty `[Unreleased]` in dev) shows only its heading.
- A per-toast `position` works in svelte-sonner (`toast(…, { position })`, the `Toaster` renders all positions). A second `Toaster` isn't needed.
- The new-build toast has a close button (`closeButton: true`). It has no timeout, so it needs a way to be dismissed even on desktop. It is guarded with `dev`; on top of that, SvelteKit sets `pollInterval` to 0 in dev.
- The scrollspy: the active version is the first one that crosses a line just under the top edge (under the `Verze` bar on mobile). After a click / deep link, scrollspy ignores the in-between versions until `scrollend` (+100 ms, a fallback of 1 s), so a short last version that can't scroll to the top stays highlighted. `replaceState` is delayed by 150 ms (browsers limit how often history can be changed). Without a hash and at the top of the page, the URL doesn't change.
- Mobile drawer: `noBodyStyles`, so vaul in Safari doesn't make `body` `position: fixed` (that would break the sticky bar). The chosen version is scrolled to only after the drawer's closing animation ends. While the drawer is open, the header and the bar are above its overlay, the same as on the timetable.
- `/changelog` sets `document.title = 'Changelog'` and restores it on leaving. `<svelte:head><title>` would stay set on other pages, because they don't set a title.
- `server.fs.allow`: I couldn't tell whether it is needed, because I can't run dev. The plugin reads the file from Node (`readFileSync`), not through the dev server, so it most likely isn't needed. I kept it as a safety net, as the issue says.

### Not verified
- Everything runtime-related in a browser (none is available here):
  - the page on desktop and on a phone, scrollspy, the drawer, deep links, the switch;
  - the dots and the toasts (`localStorage.v = '1.1'`);
  - the footer.
- Dev (`pnpm dev` is off limits): that editing `CHANGELOG.md` reloads the module (HMR through `addWatchFile`), that `[Unreleased]` appears, and that a broken file shows the error in dev.
- New-build detection after a deploy (`pnpm -C web preview`, a rebuild with a different commit).
- **nginx:** `/_app/version.json` and `index.html` must have `Cache-Control: no-cache`, otherwise polling sees a cached old version. `/_app/immutable/` can be cached long.
- CI with `fetch-depth: 0` and the build step (I don't push).
- The commit links lead to a private repository (404 for users) until it is made public.
- Every build environment other than CI (Docker / deploy) needs the full history with tags, otherwise the links disappear. A shallow clone at least warns.

### Questions / notes
- In dev, the mobile bar initially says `Verze Unreleased` (it is the first version). That only happens in dev.
- A clean build gets the same `kit.version` as a previous clean build of the same commit, so redeploying the same commit doesn't trigger the toast. That is intended.
- The plugin runs one `git rev-parse` per version, also on every reload of the changelog in dev. That's fine at this size; with many versions, one `git for-each-ref refs/tags` call would do.
- A tag that points outside HEAD's history (another branch) still gets a link. That's harmless.

### Changelog proposal
- feat: **Changelog.** Nová stránka se seznamem změn v jednotlivých verzích, odkaz je v menu profilu.
- feat: Po vydání nové verze upozorní Bacache na novinky a zelená tečka v menu vede na changelog.
- feat: Když je během používání nasazena nová verze, nabídne Bacache obnovení stránky.
- feat: Patička ukazuje, jaká verze Bacache právě běží.
- feat: U každé verze v changelogu je odkaz na její zdrojový kód na GitHubu.
