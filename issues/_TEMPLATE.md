---
id: NNN
title: Short title
status: todo            # todo | in-progress | blocked | review | done
base_branch: master     # master | multischool
model_hint: sonnet      # model of the main session the human starts: haiku (simple, unambiguous) | sonnet
depends_on: []          # e.g. [001, 002]
---

## Context
Why we're doing this. Links to relevant files and places in the code the agent should read.

## Goal
1–3 sentences: what the state should be when it's done.

## Scope
Which files / modules the agent may change or create. Anything else is out of scope.

## Out of scope
What explicitly not to do (even if it looks like the logical next step).

## Design / decisions
Optional. Decisions already made (API shape, schema, signatures) with their reason. Write steps only where order matters.

## Acceptance criteria
- [ ] Verifiable points.

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

## Report
<!-- filled in by the agent according to issues/README.md -->
