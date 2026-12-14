---
id: 008
title: Translate agent instructions to English
status: review
base_branch: master
model_hint: sonnet
depends_on: []
---

## Context
All agent-facing instructions are written in Czech. The agents that work on this repo (Sonnet, Haiku) follow
English instructions at least as reliably, and Czech text costs noticeably more tokens per sentence. These files
are loaded on almost every request, so the saving repeats on every issue.

The files were rewritten in commit `bce74af` (`docs(agent): rewrite agent instructions`). That version is the source
for the translation: its content and rules stay as they are, only the language changes.

Files to read: everything listed in "Scope".

## Goal
Every agent instruction file in the repo is in English and says the same thing as before. The template is English;
an issue itself may be written in English or Czech (the human decides), and the report follows the issue's language.

## Scope
- `CLAUDE.md`
- `server/CLAUDE.md`
- `web/CLAUDE.md`
- `issues/README.md`
- `issues/_TEMPLATE.md`
- `.claude/agents/mechanic.md`
- `.claude/agents/reviewer.md`
- this file (`issues/008-translate-agent-docs.md`): status and report only

## Out of scope
- Old issues `001`–`007` (on any branch) stay untouched, in Czech.
- `.git/hooks/*` (their error messages are in Czech; they are not part of the repo).
- No change of meaning: don't add, remove, loosen or tighten any rule, and don't restructure sections. If the source is
  unclear or looks wrong, translate it faithfully and note it in the report.
- Code, comments in code, UI texts, `bruno/`, CI, build files.

## Design / decisions
- Translate faithfully, in plain natural English. Keep the existing tone: rules stated at normal volume, each with
  its reason. Don't add emphasis (bold, caps, "must", "never") that the Czech text doesn't have.
- Keep the structure of each file: the same headings (translated), tables, lists, code blocks and their order.
- Don't translate identifiers, paths, commands, branch names, status values (`todo`, `in-progress`, ...),
  frontmatter keys, commit types and scopes, or the proper name *Bakaláři*.
- The rule "UI texts are in Czech; identifiers and code comments in English" stays as a rule. Only its wording becomes English.
  The one addition the human asked for: the web has no i18n yet, so its UI stays primarily in Czech until an issue adds i18n.
- Section names that files reference across each other must match after translation. These are the current cross-references:
  - "Ověření", "Hranice", "Práce na issue a subagenti" in root `CLAUDE.md`, referenced from `server/CLAUDE.md`,
    `web/CLAUDE.md`, `issues/README.md` and `reviewer.md`
  - template sections "Kontext", "Rozsah", "Ověření", "Report", referenced from `issues/README.md` and `reviewer.md`
  - report sections "Rozhodnutí" and "Otázky / poznámky", referenced from `issues/README.md`
- Template section names become: Context, Goal, Scope, Out of scope, Design / decisions, Acceptance criteria,
  Verification, Report. The report format in `issues/README.md` uses English headings and English result values
  (`done | partial | blocked`).
- Old issues keep their Czech section names. `issues/README.md` says once that an issue may use Czech section
  names (old issues do) and that they map one-to-one to the English ones, and that the report is written in the issue's language.
- Agent `description` fields in `.claude/agents/*.md` are translated too (they decide when an agent gets used).

## Acceptance criteria
- [ ] All files in "Scope" (except this issue) are in English. The only Czech words left are proper names
      (*Bakaláři*), identifiers/paths, and literal Czech examples that the text itself quotes.
- [ ] Every rule from `bce74af` is still present, with the same meaning. No rule added or removed, apart from the
      i18n note and the issue-language note above.
- [ ] Every cross-file section reference points to a heading that exists after translation.
- [ ] Headings, tables, lists and code blocks match the source file by file.
- [ ] Nothing outside "Scope" changed; old issues are untouched.

## Verification
```bash
git diff --stat master...HEAD                                 # only files from "Scope"
git diff --stat master...HEAD -- 'issues/0*' ':!issues/008-*' # must be empty
grep -nP '[ěščřžýáíéúůťďňĚŠČŘŽÝÁÍÉÚŮŤĎŇ]' CLAUDE.md server/CLAUDE.md web/CLAUDE.md \
  issues/README.md issues/_TEMPLATE.md .claude/agents/*.md     # each hit must be an allowed exception
for f in CLAUDE.md server/CLAUDE.md web/CLAUDE.md issues/README.md issues/_TEMPLATE.md .claude/agents/*.md; do
  diff <(git show master:"$f" | grep -cE '^(#|\||- |[0-9]+\. |```)') <(grep -cE '^(#|\||- |[0-9]+\. |```)' "$f") >/dev/null \
    || echo "structure differs: $f"
done                                                          # differences must be explained in the report
```
No build checks are needed: no code changes.
Known failures on base branch: –

## Report
**Result:** done
**Branch:** agent/008-translate-agent-docs (commits: 8a8a440, 0538868)

### What I did
- Translated `CLAUDE.md`, `server/CLAUDE.md`, `web/CLAUDE.md`, `issues/README.md`, `issues/_TEMPLATE.md`,
  `.claude/agents/mechanic.md` and `.claude/agents/reviewer.md` (including agent `description` fields) to English.
- Cross-file references now point to "Verification", "Boundaries", "Working on an issue and subagents" (root `CLAUDE.md`)
  and to the English template / report sections.
- Added the two notes the human asked for: the web has no i18n yet, so the UI stays primarily Czech (root and web `CLAUDE.md`);
  an issue may be in English or Czech and the report follows its language, with a Czech → English section-name mapping (`issues/README.md`).

### Verification
- `git diff --stat master...HEAD` → only files from "Scope"; old issues untouched.
- Czech-diacritics grep → only *Bakaláři* and the intentional Czech section names in the mapping in `issues/README.md`.
- Structure check → headings, tables, list items and code fences match the source in every file
  (root `CLAUDE.md` has one more plain-text line because the intro paragraph wraps differently).
- reviewer → not run: the issue changes no code and the human asked for no subagents.

### Decisions
- `reviewer.md` got one sentence saying that older issues may use Czech section names (pointing to the mapping), so the
  reviewer can still find "Rozsah" / "Ověření" in old issues. It follows from the issue-language decision.
- The mapping in `issues/README.md` covers the template sections only; old reports' Czech headings need no mapping.

### Not verified
- Whether the English instructions actually lower token use per issue: compare on the next few issues.

### Questions / notes
- Instructions are now on `master` only; `multischool` still has the older Czech version until it is merged or copied there.
- The git hooks' error messages stay in Czech (out of scope).
