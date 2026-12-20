# Issues – workflow

Each task is one file `issues/NNN-short-description.md` (e.g. `003-podman-db.md`). A human writes them, you work on them.
The template is in `issues/_TEMPLATE.md`. An issue may be written in English or Czech. Write the report in the issue's
language. Czech section names (used by older issues) map one-to-one to the English ones: Kontext = Context,
Cíl = Goal, Rozsah = Scope, Mimo rozsah = Out of scope, Postup / návrh řešení = Design / decisions,
Akceptační kritéria = Acceptance criteria, Ověření = Verification.

## Statuses (`status` in the frontmatter)

| Status | Set by | Meaning |
|---|---|---|
| `todo` | human | Ready to be worked on. |
| `in-progress` | agent | You are working on it. |
| `blocked` | agent | You can't continue without the human's answer. The questions are in the report. |
| `review` | agent | Done, waiting for review by the human. |
| `done` | human | Reviewed and merged. |

## Workflow

1. If the human doesn't name a specific issue, take the `todo` with the lowest number whose `depends_on` are all `done`.
2. Read the whole issue and the files listed under "Context". Set `status: in-progress`.
3. Create the branch `agent/NNN-short-description` from the branch given in `base_branch`.
4. Implement within the issue's scope (for subagents see "Working on an issue and subagents" in `CLAUDE.md`).
5. Run the issue's "Verification" and fix the failures you caused.
6. Have `reviewer` check the diff against the issue once (give it the path to the issue and `base_branch`). Fix blocking findings.
7. Fill in `## Report`, set `status: review` and commit everything on the agent branch.

## When to switch to `blocked`

- The task contradicts itself, or doesn't match the actual state of the code (a file doesn't exist, a function looks different from what the issue describes).
- Completing it would require breaking the "Boundaries" in `CLAUDE.md` or touching things outside the "Scope".
- There are several reasonable solutions, the issue doesn't say which to pick, and the choice would be hard to reverse (DB schema, API shape, UX).
- The environment doesn't work the way the instructions assume (a tool is missing, a command fails even before your change) and the issue can't be finished without it.

In that case write specific questions into the report, including the options you see, set `blocked`, commit the work
in progress (if any) and stop. Guessing here leads to work the human throws away. Small ambiguities where one solution
is clearly the most reasonable, decide yourself and list them under "Decisions". Outdated or contradictory instructions
in `CLAUDE.md` that you run into go under "Questions / notes".

## Report format

The report goes at the end of the issue file under `## Report`. Fill an empty section with "–".
"Changelog proposal" is optional: leave it out when users notice nothing.

```markdown
## Report

**Result:** done | partial | blocked
**Branch:** agent/NNN-short-description (commits: abc1234, def5678)

### What I did
- Briefly, in bullet points, with links to files.

### Verification
- `command` → result (OK / number of failures; for failures, whether they already failed on the base branch)
- reviewer → no blocking findings / what was fixed

### Decisions
- What I had to decide myself and why.

### Not verified
- What couldn't be verified statically and a human has to test (runtime behavior, UI, migrations against the DB).

### Questions / notes
- Questions for the human, problems found outside the scope (not fixed), outdated instructions.

### Changelog proposal
- feat: … (user-facing Czech lines in the CHANGELOG.md format; only changes users notice, `internal` sparingly)
```
