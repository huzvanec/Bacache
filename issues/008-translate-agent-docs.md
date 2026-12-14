---
id: 008
title: Translate agent instructions to English
status: todo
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
Every agent instruction file in the repo is in English and says the same thing as before. Issues written from now on
use the English template, so agents write their reports in English.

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
- Section names that files reference across each other must match after translation. These are the current cross-references:
  - "Ověření", "Hranice", "Práce na issue a subagenti" in root `CLAUDE.md`, referenced from `server/CLAUDE.md`,
    `web/CLAUDE.md`, `issues/README.md` and `reviewer.md`
  - template sections "Kontext", "Rozsah", "Ověření", "Report", referenced from `issues/README.md` and `reviewer.md`
  - report sections "Rozhodnutí" and "Otázky / poznámky", referenced from `issues/README.md`
- Template section names become: Context, Goal, Scope, Out of scope, Design / decisions, Acceptance criteria,
  Verification, Report. The report format in `issues/README.md` uses English headings and English result values
  (`done | partial | blocked`).
- Old issues keep their Czech section names. `issues/README.md` says once that older issues may use Czech section
  names and that they map one-to-one to the English ones.
- Agent `description` fields in `.claude/agents/*.md` are translated too (they decide when an agent gets used).

## Acceptance criteria
- [ ] All files in "Scope" (except this issue) are in English. The only Czech words left are proper names
      (*Bakaláři*), identifiers/paths, and literal Czech examples that the text itself quotes.
- [ ] Every rule from `bce74af` is still present, with the same meaning. No rule added or removed.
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
<!-- filled in by the agent according to issues/README.md -->
