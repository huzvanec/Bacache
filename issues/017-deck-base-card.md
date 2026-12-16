---
id: 017
title: "Lesson deck: keep the whole class's day together in the first card"
status: review
base_branch: master
model_hint: sonnet
depends_on: [015]
---

## Context
Since 015, a time window with more parallel rows than fit the day row is drawn as a deck (`lesson-stack.svelte`):
one card per parallel row of `Day.lessons`, cycled with the pill, arrows or a swipe. For simultaneous seminars this
works well and stays as it is.

It breaks on an ordinary day with one long extra lesson. Example class timetable: M, Bi, Aj1/Aj2 (class split in
half), Čj, and a whole-day history seminar excursion. The server builds rows from student groups, so the window has
four rows:

1. M Bi __ Čj (whole class)
2. __ __ Aj1 __
3. __ __ Aj2 __
4. whole-day history

Four rows don't fit on a phone, so the deck shows four cards, and the class's normal day is torn apart. What the author
wants is two cards: 1. `M Bi Aj1/Aj2 Čj` drawn like a normal day (M, Bi, Čj full height, Aj1 and Aj2 halves);
2. the history excursion.

Rule agreed with the author: an exception based on the **whole-class group**. In a class timetable, the rows of
whole-class lessons form a "base card", and rows that only fill the gaps between whole-class lessons (the split
groups) join it. Everything else stays one row per card. Seminars that run at the same time as nothing whole-class
therefore stay one per card, as now.

Read: `web/src/lib/components/lesson-stack/lesson-stack.svelte`, `web/src/lib/components/lesson/lesson.svelte`
(the whole-class check in `heightPercentage`, `fullHeight`), `web/src/routes/timetable/+page.svelte`
(`maxParallelRows`, where `LessonStack` is rendered), `web/src/types/timetable.d.ts`.

## Goal
In a class timetable, a deck's first card shows the class's normal day (whole-class lessons plus the split groups in
their gaps) laid out like a normal day. Decks without whole-class lessons behave exactly as now.

## Scope
- New `web/src/lib/deck.ts` (pure functions, no Svelte)
- `web/src/lib/components/lesson-stack/lesson-stack.svelte`
- `web/src/lib/components/lesson/lesson.svelte`, only to use the shared whole-class helper
- `web/src/routes/timetable/+page.svelte`
- This issue file (report)

## Out of scope
- Gestures, pill, animations, pile look of the deck. Keep them as they are; they now cycle cards instead of rows.
- When a window becomes a deck (still `parallelGroups.length > maxParallelRows`).
- Server, API, types, filtering, 016.

## Design / decisions

**1. `src/lib/deck.ts`.** Pure functions, so the rule is readable in one place:

```ts
/** A card of the deck: the parallel rows it shows. */
export type DeckCard = Lesson[][];

export function isWholeClassLesson(lesson: Lesson, classAbbreviation: string | null): boolean;
export function buildDeckCards(rows: Lesson[][], opts: { classAbbreviation: string | null; maxRows: number }): DeckCard[];
/** Splits a card into independent sub-windows: groups of rows connected by time overlap, in row order. */
export function subWindows(card: DeckCard): Lesson[][][];
```

- **Whole-class lesson:** the same check `lesson.svelte` does today: exactly one group and its abbreviation equals the
  class abbreviation. Move it here and use it from `lesson.svelte` too. `classAbbreviation` is `null` outside class
  timetables, then nothing is whole-class.
- **Overlap** of two lessons: `a.start < b.end && b.start < a.end` (seconds). Two rows overlap when any of their
  lessons do.
- **Anchor rows:** rows in which every lesson is whole-class.
- **`buildDeckCards`:**
  1. No anchor rows → one card per row in the given order (today's behaviour).
  2. Otherwise the base card starts with all anchor rows. Then each other row, in the given order, joins the base card
     if it overlaps no anchor row **and** after adding it every sub-window of the base card has at most `maxRows`
     rows. A row that doesn't qualify stays out.
  3. Result: the base card first, then one card per remaining row in the given order.
  4. If that yields a single card, return it as is; the caller then draws the window normally (see 3).
- **`subWindows`:** connected components of the "rows overlap" relation, ordered by their earliest start; rows inside
  a component keep their order.

Example from the context: anchor = row 1; Aj1 and Aj2 don't overlap it and form a sub-window of 2 rows, so they join;
history overlaps the anchor, so it gets its own card. Result: 2 cards. Eight simultaneous seminars without whole-class
lessons: 8 cards, as now.

**2. `lesson-stack.svelte`.** Takes the cards instead of treating every row as a card (prop `cards: DeckCard[]`
computed by the page, or compute it inside from new props; your choice, but `buildDeckCards` is the single place of the
rule). The pager, `aria-label` (`karta 2 z 5`), cycling and animations count cards.

- **Base card** (the first card when it came from anchor rows): for each sub-window, render its rows with `Lesson` and
  `parallelGroups` = rows in the sub-window, `parallelGroupIndex` = the row's index in it, without `fullHeight`. So it
  looks exactly like a normal day: M, Bi, Čj full height, Aj1 and Aj2 halves, and a lone split-group lesson at 50 %
  height as in the normal timetable.
- **Single-row cards:** as now (`parallelGroups=1`, `fullHeight`).
- Cards behind the front still span the whole window.

**3. `+page.svelte`.** Pass what the deck needs (`maxRows` from `maxParallelRows`, the class abbreviation for class
timetables, `null` otherwise). When `buildDeckCards` returns a single card for a window over the threshold, render that
window as now without a deck. That can't happen in the examples above, it is a safety net.

## Acceptance criteria
- [ ] `src/lib/deck.ts` contains the whole-class check, `buildDeckCards` and `subWindows`. `lesson.svelte` uses the
      shared whole-class check; its behaviour is unchanged.
- [ ] Class timetable, day M, Bi, Aj1/Aj2, Čj + a whole-day lesson, on a phone: a deck of 2 cards. Card 1 looks like
      the normal day (Aj halves), card 2 is the whole-day lesson.
- [ ] Simultaneous seminars without whole-class lessons: one row per card, as before.
- [ ] A split-group row that overlaps a whole-class lesson, or that would push a base sub-window over `maxRows`, gets its
      own card.
- [ ] Teacher and room timetables: decks behave as before.
- [ ] Pager, gestures, arrows and animations work with cards.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: `pnpm -C web check` reports 4 warnings in `google-button.svelte` (0 errors).

The human tests by hand afterwards with real data: the excursion day, a seminar block, teacher and room timetables.

## Report

**Result:** done
**Branch:** agent/017-deck-base-card (commits: 72ae980, 06b6bf1, 8ee0985)

### What I did
- New [`web/src/lib/deck.ts`](../web/src/lib/deck.ts): `isWholeClassLesson`, `isAnchorRow`, `buildDeckCards`, `subWindows` (union-find over row overlap, components sorted by earliest start).
- [`lesson.svelte`](../web/src/lib/components/lesson/lesson.svelte) uses `isWholeClassLesson` in `heightPercentage`.
- [`lesson-stack.svelte`](../web/src/lib/components/lesson-stack/lesson-stack.svelte): new props `classAbbreviation`, `maxRows`; the cards come from `buildDeckCards`, and the pager, `aria-label`, cycling and animations count cards. The base card renders each sub-window like a normal window (`parallelGroups` = rows in the sub-window, no `fullHeight`). Single-row cards render as before.
- [`+page.svelte`](../web/src/routes/timetable/+page.svelte): `classAbbreviation` (null outside class timetables) and `isDeck()` (more rows than fit **and** more than one card). `isDeck` decides both the deck rendering and the pill room after the grid (`gridEndReserve`), so the single-card safety net also reserves no pill room.

- Fix after the author's feedback: in the deck, lessons of a row are drawn joined (sharp corners) only when they touch in time (`touchesPrevious` / `touchesNext` in `deck.ts`), not just by position in the row. A deck's window next to a whole-day lesson spans breaks, so before this fix M, Bi and Čj on the base card had sharp corners across the breaks.

### Verification
- `pnpm -C web check` → 0 errors, 4 warnings (the known `google-button.svelte` ones)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK
- Ran `buildDeckCards` in a throwaway script on the context example, outside the repo. With `maxRows=2` it gives 2 cards (base: M Bi Čj | Aj1 | Aj2; history). With `maxRows=1` Aj2 gets its own card. Without a class abbreviation it gives 4 cards.
- reviewer → no blocking findings. Optional suggestions not applied: memoising `subWindows(card)` (negligible cost); `buildDeckCards` runs on the page and in the deck with the same `maxRows`.

### Decisions
- The deck computes the cards itself from `parallelGroups`, `classAbbreviation` and `maxRows`. The page calls `buildDeckCards` only to decide whether to draw a deck, so the rule stays in one function.
- `current` resets to card 1 when the timetable changes **or the card count changes**, for example after a resize regroups the cards. It does not reset on every height change. A throw or pull-back in progress is dropped in that case.
- `isAnchorRow` is an extra export. The deck uses it to recognise the base card: the first card is the base card exactly when its first row is an anchor row.
- `isWholeClassLesson` returns false when `classAbbreviation` is null, as the issue specifies. This differs from the old `lesson.svelte` code only for a class whose abbreviation is null; the old code compared null === null and treated the lesson as whole-class. No such class is expected.
- The class abbreviation on the page is read only when `'class' in timetable`, so a stale teacher or room timetable shown while the type switches cannot crash.

### Not verified
- UI with real data: the excursion day (2 cards, Aj halves on card 1), a seminar block, teacher and room timetables, and swipes, arrows and the pill with cards.

### Questions / notes
- –
