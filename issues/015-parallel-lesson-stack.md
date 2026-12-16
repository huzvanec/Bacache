---
id: 015
title: "Timetable redesign 2/3: collapse crowded parallel lessons into a stack"
status: review          # revision 2, see "## Revision 2"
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

## Revision 2 (after the human's review)

The first version (commits a673061, bac6fac, 43475b3) works as specified, but the design was wrong. Continue on the
same branch `agent/015-parallel-lesson-stack`. Keep `expanding-detail.svelte` and its use in `lesson.svelte` /
`day-event.svelte` (bac6fac), and keep the collapse threshold in `+page.svelte` (design point 2). Replace design point 3
and the stack acceptance criteria with what follows.

**What was wrong.** A window chains everything that overlaps, so it can hold lessons with different start and end
times (a 10:00–11:30 seminar, a double lesson 10:00–10:45 + 10:50–11:35, a single 10:50–11:35 lesson). One tile
spanning the whole window hides those times and looks unlike everything else: outside the stack, a double lesson is
two tiles joined at the corners, inside it everything melts into one block. The list in the popup then has to explain
it afterwards and is hard to read.

**New design: a deck of parallel rows you cycle through.** A card of the deck is one parallel row of the window
(`Lesson[]`, a sequence of lessons for the same students, e.g. a double lesson or a single seminar), not a lesson.

- **Front card:** the row's lessons rendered with `Lesson`, exactly like a window that fits: their own start, end and
  width, `adjacentLeft` / `adjacentRight` as today, full height of the lessons area (`parallelGroups = 1`,
  `parallelGroupIndex = 0`). Clicking a lesson opens its normal lesson detail. A row with a single lesson is simply
  a card with one tile; where the row has no lesson, the front card leaves the grid empty.
- **Cards behind:** two more cards, offset a few px up and to the right (layer 1, layer 2), drawn as plain bordered
  cards spanning the whole window (earliest start to latest end), without content and without pointer events. Cards
  deeper than layer 2 are invisible. They must stay inside the day row and not cover the neighbouring windows.
- **Order:** rows in the order of `Day.lessons`. The deck starts at the first row. The position is component state and
  resets when the timetable changes.
- **Pager pill** at the top-right corner of the window, above the cards: `‹ 2/5 ›`, two buttons with `aria-label`
  `Předchozí` / `Další`, wrapping around. It must be large enough to tap on a phone (at least 24 px high) and must not
  hide the time of the front lessons more than necessary.
- **Swipe:** vertical swipe on the deck cycles too: up = next, down = previous. Implement with pointer events and
  `touch-action: pan-x` on the deck, so that a horizontal swipe still scrolls the grid natively and the browser's
  pull-to-refresh can't start on the deck. A swipe counts when the vertical distance is ≥ 30 px and larger than the
  horizontal distance. After a swipe, the click that follows is ignored (it must not open a lesson detail). No new
  dependencies.
- **Keyboard:** the deck is focusable (or the pill is); ArrowUp / ArrowDown cycle when it has focus.
- **Animation:** on "next" the front card moves up-right into the back and fades, layer 1 comes to the front, layer 2
  becomes layer 1; "previous" is the reverse. CSS transitions on `transform` / `opacity`, about 250 ms. The front
  card's lessons fade in after the move; no layout jump of the rest of the grid.
- **Remove** the stack tile with the `×N` badge, the subject-abbreviation line, the stack detail popup with its list,
  and `paralelniHodiny` from `czech.ts` if nothing else uses it. `aria-label` of the deck: e.g.
  `Paralelní hodiny 10:00–11:35, karta 2 z 5`.

The demo the human approved: a day with M, ČJ, then a deck of 5 rows between 10:00 and 11:35 (SBi 10:00–11:30,
AJ 10:00–10:45 + 10:50–11:35, SD 10:00–11:30, SCh 10:00–11:30, Tv 10:50–11:35), then F. With AJ in front, it looks
exactly like a normal double lesson; with Tv in front, the space from 10:00 to 10:50 is empty.

Acceptance criteria for revision 2 (they replace the stack criteria above):
- [ ] A window over the threshold renders as a deck of its parallel rows. The front row looks and behaves exactly
      like normal lessons (positions, joined corners, lesson detail on click).
- [ ] Two cards are visible behind the front card, spanning the window, inside the day row.
- [ ] The pill shows `current/total`, cycles both ways with wrap-around and is tappable on a phone.
- [ ] Vertical swipe on the deck cycles (up = next, down = previous), a horizontal swipe still scrolls the grid, and
      a swipe never opens a lesson detail.
- [ ] ArrowUp / ArrowDown cycle when the deck has focus.
- [ ] The old stack tile, badge, subject line and list popup are gone.

In the report, add a `### Revision 2` subsection under the existing report instead of rewriting it.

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

### Revision 2

**Result:** done
**Commits:** 31eea90 (issue), 42a3901 (deck), 38bdb0a (review fixes). Kept from revision 1: bac6fac
(`expanding-detail.svelte`) and the collapse threshold in `+page.svelte`.

#### What I did
- [`lesson-stack.svelte`](../web/src/lib/components/lesson-stack/lesson-stack.svelte) is now a deck: one card per
  parallel row, in `Day.lessons` order, starting at the first row.
  - The front card is the row's lessons rendered with `Lesson` (`parallelGroups=1`, `parallelGroupIndex=0`,
    `adjacentLeft`/`adjacentRight`), positioned exactly like normal lessons. They sit in a layer that stretches from the
    window out to the lessons area's edges.
  - Two plain bordered cards behind it, offset 4 and 8 px up/right, spanning the window and narrowed by 8 px, so the deepest
    one ends at the window's right edge. Deeper cards are invisible. Non-front cards are `inert` and have no pointer events.
  - Pager pill `‹ 2/5 ›` at the top-right (`Předchozí` / `Další`, 24 px buttons, wrap-around).
  - Vertical swipe with pointer events and `touch-action: pan-x`: ≥ 30 px and more vertical than horizontal; up = next,
    down = previous. The click after a swipe is swallowed in the capture phase.
  - ArrowUp = next, ArrowDown = previous while focus is inside the deck.
  - Animation: cards move on `transform` / `opacity` (250 ms). The front lessons fade in after the move. The rest of the
    grid doesn't move.
  - `aria-label` `Paralelní hodiny 10:00–11:35, karta 2 z 5`. The position resets when the timetable changes (writable `$derived`).
- Removed the stack tile, `×N` badge, subject line, list popup and `paralelniHodiny` from `czech.ts`.
- `+page.svelte`: passes `timetableType` to the deck again (the front lessons need it).

#### Verification
- `pnpm -C web check` → 0 errors, 4 warnings (the known `google-button.svelte` ones)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK, no warnings
- reviewer → no blocking findings. Fixed from its suggestions:
  - Focus moves to `Další` when arrow keys make a focused front lesson inert.
  - Non-front cards get `overflow-x-clip`, so their translated full-width lessons layer can't widen the scroll area.
  - A pending post-swipe click suppression no longer swallows a keyboard Enter.

  I verified these myself with the commands above and didn't run the reviewer a third time.

#### Decisions
- The pill is the keyboard target, not the deck (the issue allows either). The deck has no `tabindex`, and its swipe/keydown
  handlers carry a `svelte-ignore a11y_no_noninteractive_element_interactions` with the reason. Svelte flags a focusable
  `role="group"` with handlers.
- ArrowUp = next, ArrowDown = previous, matching swipe up = next and the animation (the front card goes up into the back).
- The cards behind rise up to 8 px above the lessons area into the day row's spare height. The pill sits at the top-right
  corner of the pile (top −8 px, 24 px high).

#### Not verified
- Everything at runtime: look of the pile, animation timing, swipe on a real phone (and that horizontal scrolling and
  pull-to-refresh behave), click suppression after a swipe, focus handling, threshold when resizing.

#### Questions / notes
- The pill overlaps the top-right corner of the front lessons by about 16 px, where `lesson.svelte` shows the group
  abbreviation. On a narrow window (one 45-min lesson) the ~70 px pill may also stick out left over the previous window.
  Worth checking by eye. Moving it fully above the area needs more room than the day row has.
- In a class timetable, `Lesson` with `parallelGroups=1` draws a lesson for a single partial group at 50 % height. That's
  existing behaviour, kept as the issue prescribes, so some front cards are half-height.
- A mouse drag that ends outside the deck's height doesn't cycle (no pointer capture, so that taps still reach the lesson
  buttons). Touch is unaffected.
- On a very short viewport (day row < 96 px) the 8 px rise of the back cards and pill can touch the row above.

### Follow-up after revision 2 (direct request from the human)

- f626da5: deck lessons always use the full row height (new `fullHeight` prop on `Lesson`), even for a single partial group.
- The pager pill sits to the right of the deck, vertically centred, with a fixed size (`h-16 w-7`). The top arrow is `Další` (up),
  the bottom one is `Předchozí` (down), matching swipe up = next. The keys were already ArrowUp = next / ArrowDown = previous, so
  they didn't change. The deck is now `z-20`, so the next window doesn't cover the pill.
- `pnpm -C web check` → 0 errors, 4 known warnings; `lint` OK; `build` OK. No reviewer run for this small change.
- Not verified: by design the pill overlaps the start of the next window when the gap is under ~30 px. After the day's last
  window it can stick out past the grid end and add a little horizontal scroll.

### Follow-up 2: drag gesture (direct request from the human)

- dcce142 (one commit, revert it to roll back): after 8 px of mostly vertical movement, the deck takes the pointer and the front card follows the finger,
  with resistance past half the row height. It fades as it goes, while the row it reveals rises from the first back card and
  fades in underneath: dragging up reveals the next row, dragging down the previous one.
- On release the card is thrown off and goes to the back if it was moved at least 35 % of the row height, or flicked
  (≥ 0.4 px/ms over the last 100 ms, ≥ 12 px). Otherwise it springs back. The pill buttons and arrow keys play the same throw.
  With reduced motion the front card doesn't move, only fades.
- While a card moves, that day's lessons area is lifted (`has-data-moving:z-35` in `+page.svelte`), so a card dragged
  down passes over the next day instead of under it.
- `pnpm -C web check` → 0 errors, 4 known warnings; `lint` OK; `build` OK.
- reviewer: one blocking finding, fixed: the thrown card flew back across the day when it rejoined the pile; it now snaps
  to its pile slot and only fades. Its non-blocking findings are fixed too:
  - stale throw timer on unmount or timetable change
  - stale press after a mouse release outside the deck; right and middle buttons ignored
  - drag stuck without a pointerup (`lostpointercapture`)
  - taps on the flying card (it is inert during the throw)
  - the previous row popping over the first back card at the start of a downward drag (it fades in now)

  Not re-reviewed after these fixes.
- Not verified, needs a phone:
  - the feel: thresholds, resistance and timing are constants at the top of `lesson-stack.svelte`
  - on the last day, a card thrown down may briefly add vertical scroll to the grid
  - an arrow key pressed during a finger drag throws the card; a later move of the same finger can start a new drag

### Follow-up 3 (direct request from the human)

- 9d1204c: the up arrow (pill and ArrowUp) is now previous (−1) and the down arrow (pill and ArrowDown) is next (+1).
  Swipe is unchanged (up = next), and so is the throw direction (next throws the card up).
  `check` 0 errors / 4 known warnings, `lint` OK, `build` OK.

### Follow-up 4 (direct request from the human)

- 4cb05e2: a swipe in either direction steps to the next row (+1). The card flies off in the swipe direction and the next row
  always rises underneath. The down arrow (pill, ArrowDown) = next, played as a throw down. The up arrow (pill, ArrowUp) =
  previous (−1), with its own animation: the previous row starts transparent above the back of the pile and flies to the
  front while becoming opaque, and the front card sinks to the first place behind it. With reduced motion it only fades.
- `check` 0 errors / 4 known warnings, `lint` OK, `build` OK. Not reviewed; not verified at runtime.
- cf84554 (direct request): the up arrow's previous row now starts transparent below the pile (still shifted like the back
  cards) and rises to the front, so the card moves the way the arrow points. `check` / `lint` / `build` OK.
- 668d117 (direct request): the pill no longer causes horizontal overflow after the day's last block. It goes right of the
  deck only when the lessons area has room there; otherwise left of the deck, and with no room on either side inside the
  deck's right edge. Placement uses the measured deck width (no grid layout change). Before the first measurement it
  sits inside for one frame. `check` / `lint` / `build` OK; not verified at runtime.
- 38c7a01 (direct request, replaces 668d117): instead of moving the pill left of the deck, `+page.svelte` reserves
  `DECK_PILL_ROOM_PX` (30 px, exported from `lesson-stack.svelte`) after the grid when any day's last window is a deck.
  The time scale fits into the remaining width, so the lessons shrink slightly, and the lessons area gets that much
  `margin-right`, so the pill also stays within the scroll area when the grid is wider than the screen. The pill is always
  right of the deck again. `check` / `lint` / `build` OK; not verified at runtime.
