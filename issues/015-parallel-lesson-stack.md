---
id: 015
title: "Timetable redesign 2/3: collapse crowded parallel lessons into a stack"
status: review
base_branch: master
model_hint: sonnet
depends_on: [014]
---

## Context
Second of three timetable redesign issues (014 done, 016: mobile toolbar, status messages, login page).

`Day.lessons` is `Lesson[][][]`: time windows of overlapping lessons → parallel rows in the window → lessons in
sequence in one row. `+page.svelte` renders every lesson with `lesson.svelte`, which gives each parallel row
`100 / parallelGroups` percent of the day height. That works up to about three rows. Some schools have up to eight
seminars at the same time: the tiles become a few pixels high, can't be tapped on a phone, and their text is unreadable
or overflows. The author wants no vertical overflow of the grid.

Solution agreed with the author: when a window has more parallel rows than fit the day row, it is drawn as **one
"stack" tile** that looks like a pile of cards, with a count badge and the subject abbreviations. Clicking it opens the
same expanding detail as a lesson, containing a list of all lessons in the window.

The expanding detail (backdrop, morph from the tile's rect to the centered card, content fade-in, Escape, click on the
backdrop, morph back) is currently implemented twice, in `lesson.svelte` and `day-event.svelte` (the 014 report notes
the ~50 duplicated lines). The stack would be the third copy, so this issue first extracts it into a shared component.

Read: `web/src/routes/timetable/+page.svelte` (whole file), `web/src/lib/components/lesson/lesson.svelte`,
`web/src/lib/components/day-event/day-event.svelte`, `web/src/lib/czech.ts`, `web/src/lib/portal.ts`,
`web/src/types/timetable.d.ts`.

## Goal
No parallel lesson tile is ever too small to tap or read: crowded windows become a stack tile, and its detail lists
every lesson in the window. The expanding detail exists once and is used by lessons, day events and stacks.

## Scope
- New `web/src/lib/components/expanding-detail/expanding-detail.svelte`
- New `web/src/lib/components/lesson-stack/lesson-stack.svelte`
- `web/src/lib/components/lesson/lesson.svelte`, `web/src/lib/components/day-event/day-event.svelte`
- `web/src/routes/timetable/+page.svelte`
- `web/src/lib/czech.ts`
- This issue file (report)

## Out of scope
- Filtering lessons ("only my groups"). A later issue will build on the stack.
- Toolbar, header, header height, school select, status messages, login (016).
- Server, API, `src/types/`, new dependencies.
- Changing what a lesson tile or the lesson detail shows, beyond what the refactor needs.

## Design / decisions

**1. `expanding-detail.svelte` (do this first, as its own commit).** Move the shared logic out of `lesson.svelte` and
`day-event.svelte` unchanged: the `preOpen` / `openStart` / `openFinish` state machine, `DETAIL_DURATION`, the easing,
the portal backdrop with blur, Escape, click on the backdrop, the X button, hiding the tile while the detail is open,
the morph back on close and the content fade-in after the morph.

What differs per caller and must be a prop or snippet:
- the tile (the caller renders it, gets an `open` function and a way to give the component the element to measure),
- the detail content,
- the classes of the morphing card: background (`bg-card/90`, cancelled `bg-green-950/90`, `bg-purple-950/90`),
  rounded and border sides (adjacent lessons),
- the size of the expanded card. The default is today's `h-80 min-h-80 w-1/2 max-w-150 min-w-80`. The stack needs a
  taller one (see 3).

A shape like this is fine; pick what reads best in Svelte 5:

```svelte
<ExpandingDetail cardClass={…} expandedClass={…}>
	{#snippet tile({ open, ref })} <button {@attach ref} onclick={open} …>…</button> {/snippet}
	{#snippet detail({ close })} … {/snippet}
</ExpandingDetail>
```

After the refactor, lesson and day-event behave and look exactly as before (timing, layering, Escape, focus ring,
`aria-label`). `lesson.svelte` and `day-event.svelte` keep their own tile markup and detail content.

**2. When to collapse.** In `+page.svelte`:

- Measure the height of a day's lessons area (all day rows have the same height; `bind:clientHeight` on one of them,
  or on each, your choice). It must react to resizes.
- `MIN_PARALLEL_ROW_PX` = 28 below the `lg` breakpoint, 36 from `lg` up. Use `MediaQuery` from `svelte/reactivity`
  with the same breakpoint as Tailwind `lg` (`64rem`).
- `maxParallelRows = max(1, floor(lessonsAreaHeight / MIN_PARALLEL_ROW_PX))`.
- A window (`parallelGroups` in the current loop) with `parallelGroups.length > maxParallelRows` renders one
  `LessonStack` instead of its `Lesson`s. Other windows render as now.
- The threshold is computed from pixels, not a fixed count: on a tall desktop row four or five seminars stay side by
  side, on a phone two or three.

**3. `lesson-stack.svelte`.** Props: `timetable`, `day`, `timetableType`, and the window (`Lesson[][]`).

Tile:
- Spans the window: from the earliest start to the latest end of its lessons, full height of the lessons area.
  Positioned in percent like `lesson.svelte` (same `earliest_start` / `latest_end` reference, same vertical margin).
- Looks like a pile of cards: the front card in the lesson tile style (`border-2 border-foreground bg-card/80`,
  rounded, hover `bg-muted/80`), and two cards behind it, each offset a few px up and to the right, drawn with
  borders and a darker or more transparent background. They must stay inside the day row and not cover the next
  window.
- A badge in the top-right corner: `×N`, where N is the number of lessons in the window (all rows).
- Centered, bold: distinct subject abbreviations in order of first appearance, joined with ` · `. Show at most 3,
  then ` +K` for the rest. Truncate with an ellipsis if it still doesn't fit. Lessons without a subject (cancelled)
  are not listed.
- `aria-label`: e.g. `8 paralelních hodin, 10:00–11:30`.

Detail (inside `ExpandingDetail`):
- Heading: `N paralelních hodin` / `N paralelní hodiny`, add the declension helper to `czech.ts`
  (N is always ≥ 2). Subheading: day abbreviation, date and the time range of the window, same format as the lesson
  detail.
- Below: a vertically scrollable list (scrolling only inside the card) of all lessons in the window, sorted by start
  time, then subject abbreviation. One row per lesson: subject abbreviation (bold) and name; start–end; teacher name;
  room abbreviation (+ name in muted text when it differs, like the lesson detail); group abbreviations.
  A cancelled lesson (no subject, teacher and room) is a row with `Odpadá` in the cancelled green.
- Rows are not clickable (no detail inside a detail).
- The expanded card is taller than the lesson detail: about `h-[min(36rem,85svh)]`, the same width rules.

## Acceptance criteria
- [ ] `expanding-detail.svelte` holds the only copy of the open/close logic. `lesson.svelte` and `day-event.svelte`
      use it and behave as before.
- [ ] A window with more parallel rows than `maxParallelRows` is drawn as one stack tile. The threshold follows the
      measured row height and the `lg` breakpoint, and reacts to resizing.
- [ ] Windows that fit are drawn exactly as before.
- [ ] The stack tile shows the pile, `×N`, up to 3 subject abbreviations with `+K`, and has an `aria-label`.
- [ ] Clicking the stack opens the expanding detail with the heading, time range and a scrollable list of all lessons
      in the window (sorted, cancelled ones marked). Escape, backdrop click and the X close it with the morph back.
- [ ] The grid has no vertical overflow caused by parallel lessons.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: `pnpm -C web check` reports 4 warnings in `google-button.svelte` (0 errors).

The human tests by hand afterwards: a week with many parallel seminars on a phone and on desktop, resizing the window
across the threshold, a teacher and a room timetable, lesson and day-event detail still working.

## Report
**Result:** done
**Branch:** agent/015-parallel-lesson-stack (commits: a673061, bac6fac, 43475b3)

### What I did
- New [`expanding-detail.svelte`](../web/src/lib/components/expanding-detail/expanding-detail.svelte): the only copy of the
  open/close morph (state machine, `DETAIL_DURATION`, easing, portal backdrop with blur, Escape, backdrop click, X button,
  tile hidden while open, content fade-in). Props: `cardClass`, `expandedClass` (default `h-80! min-h-80! w-1/2! max-w-150! min-w-80!`),
  `contentClass`, snippets `tile({ open, ref })` (`ref` is a Svelte attachment) and `detail()`. Own commit (bac6fac).
- [`lesson.svelte`](../web/src/lib/components/lesson/lesson.svelte) and [`day-event.svelte`](../web/src/lib/components/day-event/day-event.svelte)
  use it; their tile markup and detail content are unchanged (same classes, `aria-label`, focus ring, class merge order).
- New [`lesson-stack.svelte`](../web/src/lib/components/lesson-stack/lesson-stack.svelte): tile spanning the window
  (earliest start – latest end, full height, same 2 px vertical margin), a pile of three cards offset 4 px up/right inside
  the tile, `×N` badge, up to 3 distinct subject abbreviations joined with ` · ` + ` +K`, truncated, `aria-label`
  `N paralelních hodin, 10:00–11:30`. Detail: heading, day/date/time range, list scrolling inside the card (sorted by start,
  then abbreviation), cancelled rows `Odpadá` in green; expanded card `h-[min(36rem,85svh)]`.
- [`czech.ts`](../web/src/lib/czech.ts): `paralelniHodiny(n)`.
- [`+page.svelte`](../web/src/routes/timetable/+page.svelte): `bind:clientHeight` on each day's lessons area,
  `MediaQuery('min-width: 64rem')`, `MIN_PARALLEL_ROW_PX` 28 / 36, `maxParallelRows = max(1, floor(h / min))`;
  windows with more rows render one `LessonStack`, the rest render as before.

### Verification
- `pnpm -C web check` → 0 errors, 4 warnings (the known `google-button.svelte` ones)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK, no warnings
- reviewer → no blocking findings

### Decisions
- `LessonStack` doesn't take `timetableType`: nothing in it needs it and `svelte/no-unused-props` fails on an unused
  prop. Easy to add when the filtering issue needs it.
- Subject abbreviations on the tile follow the detail's sort order (start time, then abbreviation) rather than raw
  `Day.lessons` order, so the tile and the list agree.
- Until a lessons area is measured, nothing collapses (`maxParallelRows` = ∞), so windows that fit never flash as a stack;
  a crowded window may show as thin lessons for the first frame.
- `ExpandingDetail` got a `contentClass` prop: the stack's detail is top-aligned with a scrolling list, the others stay centered.
- Group abbreviations in the stack list are shown raw (as in the lesson detail), not shortened like on the lesson tile.

### Not verified
- Everything at runtime: the morph of lessons, day events and stacks (open/close, Escape, backdrop, X), the pile look,
  the threshold when resizing across sizes and the `lg` breakpoint, list scrolling on a phone, teacher and room timetables.

### Questions / notes
- –
