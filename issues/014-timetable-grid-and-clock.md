---
id: 014
title: "Timetable redesign 1/3: fixed time scale, readable time labels, live clock and now line"
status: in-progress
base_branch: master
model_hint: sonnet
depends_on: [013]
---

## Context
First of three issues that redesign the timetable page (015: parallel lessons collapsed into a "stack",
016: compact mobile toolbar, status messages, login page). This one changes how the grid maps time to pixels and adds
a live clock. 015 and 016 build on it, so keep the structure easy to extend, but don't implement anything from them.

Problems today, all in `web/src/routes/timetable/+page.svelte` and `web/src/lib/components/lesson/lesson.svelte`:

1. **Dynamic width.** A day row stretches to the available width (`flex-1 min-w-300`), and lessons are positioned in
   percent of `latest_end − earliest_start`. A teacher with two lessons gets two lessons across the whole screen, so
   timetables can't be compared and short ones look broken.
2. **Time labels overlap.** `timeLines` draws a line and a label for every distinct start/end time in the week. The
   odd/even alternation helps a bit, but times from different days (8:00, 8:05, 8:10 …) still pile up on top of each
   other.
3. **Nothing updates over time.** `dayjs()` is read once inside `$derived`/markup, so "Data jsou stará …", the enabled
   state of "Aktualizovat" and the highlighted day go stale when the page stays open (e.g. over midnight).
4. **Bug:** today's day is detected with `date.date() === dayjs().date()`, i.e. by day of month only. Viewing
   another month highlights the wrong day (e.g. 15 January while today is 15 December).
5. **Week label** always shows `51/2026`. The people using it think in "this week / next week".

Read: `+page.svelte` (whole file), `lesson.svelte`, `web/src/lib/dayjs.ts`, `web/src/lib/czech.ts`,
`web/src/types/timetable.d.ts`, `web/src/app.css`, `web/src/lib/components/ui/scroll-area/`.

Data shape (server, unchanged): `Day.lessons` is `Lesson[][][]`: time windows of overlapping lessons → parallel rows
in the window → lessons in sequence in one row. `earliest_start` / `latest_end` are the bounds of the whole week.

## Goal
Lessons have a consistent width per minute, time labels don't overlap, and the page shows the current time and keeps
every time-dependent text correct while it stays open.

## Scope
- `web/src/routes/timetable/+page.svelte`
- `web/src/lib/components/lesson/lesson.svelte`, only if the positioning change needs it
- New `web/src/lib/clock.svelte.ts`
- `web/src/lib/dayjs.ts`, `web/src/lib/czech.ts` (helpers for the week label, if needed)
- `web/src/app.css`, only for a new color variable if you add one
- This issue file (report)

## Out of scope
- Collapsing many parallel lessons (015). Parallel rows keep splitting the day height as now.
- Header, toolbar layout, school select, error/status messages, login page (016).
- The stale-response race of the "Aktualizovat" button (it is a known backlog item).
- Server, API, types in `src/types/`.
- New dependencies.

## Design / decisions

**1. Shared clock: `src/lib/clock.svelte.ts`.** One reactive source of "now" for the whole app, built on
`createSubscriber` from `svelte/reactivity` (check the signature in `node_modules/svelte`):

```ts
export const clock = { get now(): dayjs.Dayjs }   // reading `clock.now` in an effect/derived/template subscribes
```

- Ticks every 30 s while something reads it. The interval starts with the first subscriber and stops with the last.
- On `visibilitychange` to visible: tick immediately. While the tab is hidden, the interval may keep running or be
  paused, your choice, but the value must be fresh right after the tab becomes visible.
- Returns a `dayjs` from `$lib/dayjs` (so `isoWeek` is available).

Use `clock.now` everywhere the page needs the current time: today's day highlight, `dataAgeMinutes`, the "Aktualizovat"
enabled state, the week label, the now line. No other `dayjs()` calls for "now" remain in the page. `selectedDate`
initialisation and the "jump to today" button may keep `dayjs()`.

**2. Fixed time scale.**

```ts
const PX_PER_MINUTE_MIN = 2;
const PX_PER_MINUTE_MAX = 3.5;
pxPerMinute = clamp(availableWidth / spanMinutes, PX_PER_MINUTE_MIN, PX_PER_MINUTE_MAX)
```

- `spanMinutes` = `latest_end − earliest_start` of the timetable. `availableWidth` = measured width of the scroll
  viewport minus the day-label column and gap (`bind:clientWidth` or a `ResizeObserver`; it must react to window
  resizes).
- The lessons area of every day row gets an explicit width of `spanMinutes * pxPerMinute` px and no longer stretches
  (drop `flex-1` / `min-w-300` from the row's lesson area). Keeping the percent-based positioning in `lesson.svelte`
  relative to that fixed-width box is fine and preferred, because it keeps `lesson.svelte` almost untouched.
- Effect: on phones the scale is always 2 px/min (a 45-minute lesson = 90 px) and the grid scrolls horizontally;
  on desktop a normal class timetable still fills the screen; a short teacher timetable stops at 3.5 px/min and
  leaves empty space on the right.
- The time-line overlay uses the same width.

**3. Time labels in two tiers.** Keep a line for every distinct start/end time, but compute the labels in pixels:

- Candidates = distinct start/end times. Priority = how many lessons in the displayed week start or end at that time
  (higher first), ties by time ascending.
- Greedy placement in priority order: place the label in tier 0 if it is at least `LABEL_MIN_GAP_PX` (≈ label width
  + 4 px; `HH:MM` in `text-xs` is ≈ 32 px, so start with 40) from every label already in tier 0; otherwise tier 1 with
  the same rule; otherwise the label is hidden.
- Tier 0 sits at the top of the header row, tier 1 below it (the header is `h-10`, two `text-xs` rows fit). The line
  of a hidden label stays, visually weaker than the labelled ones (e.g. lower opacity). Replace the odd/even styling
  with tier-based styling.
- Keep the current edge handling so the first and last label don't overflow the grid.

**4. Now line.**

- An orange vertical line (`bg-orange-500` or a new `--now` color in `app.css`) across all day rows at the current
  time, plus a small orange pill with `HH:mm` in the header row, above the time labels.
- Shown only when one of the displayed days is today (`isSame(now, 'day')`) and the current time is within
  `[earliest_start, latest_end]`. Position from `clock.now`, so it moves every 30 s.
- It must not block clicks on lessons (`pointer-events-none`) and must stay below the sticky day-label column and the
  lesson detail overlay.
- When a timetable of the current week is loaded and the line is outside the visible part of the scroll viewport,
  scroll horizontally once so the line is about a third from the left edge. Only once per loaded timetable, not on
  every clock tick, and never while the user is scrolling afterwards. Find how to reach the viewport element in the
  shadcn `ScrollArea` (bits-ui), don't edit the generated component.

**5. Today highlight.** `dayjs(day.date).isSame(clock.now, 'day')` instead of comparing `date()`.

**6. Week label.** Week offset = `selectedDate.startOf('isoWeek')` vs `clock.now.startOf('isoWeek')` in weeks:

| Offset | Label |
|---|---|
| −1 | `Minulý týden` |
| 0 | `Tento týden` |
| +1 | `Příští týden` |
| other | as now: `Týden` (desktop only) + `51/2026` |

The button gets a `title` with the date range of the week, e.g. `14. 12. – 20. 12. 2026`. Make sure the labels fit the
button on a 360 px wide phone without wrapping.

**7. Day description.** When a day has no lessons and a non-empty `day_description` (holidays, school events), show
the description in the day row, muted and vertically centered, starting at the left edge of the lessons area.

## Acceptance criteria
- [ ] `src/lib/clock.svelte.ts` exists, built on `createSubscriber`, ticking every 30 s and immediately when the tab
      becomes visible. The timetable page reads "now" only from it (except `selectedDate` init and the "today" button).
- [ ] Lesson width depends only on its duration and `pxPerMinute`, which is clamped to 2–3.5 px/min and recomputed on
      resize. A timetable with two lessons doesn't stretch across the screen.
- [ ] No two visible time labels overlap. Hidden labels keep their (weaker) line.
- [ ] The orange now line with the time pill is visible in the current week within school hours, moves over time,
      doesn't block clicks, and the grid scrolls to it once after loading when it's off-screen.
- [ ] Today's day is highlighted by full date, and the highlight, "Data jsou stará …", the "Aktualizovat" state and the
      week label update while the page stays open.
- [ ] The week button shows `Minulý týden` / `Tento týden` / `Příští týden`, other weeks as before, with the date
      range in `title`.
- [ ] Days without lessons show their `day_description`.
- [ ] Lesson detail (click, animation, close) works as before.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

The human tests by hand afterwards: phone and desktop width, a class and a teacher with few lessons, previous / this /
next week, a week in another month, leaving the page open across a lesson boundary.

## Report
<!-- filled in by the agent according to issues/README.md -->
