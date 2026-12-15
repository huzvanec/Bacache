---
id: 014
title: "Timetable redesign 1/3: fixed time scale, readable time labels, live clock and now line"
status: review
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
- [x] `src/lib/clock.svelte.ts` exists, built on `createSubscriber`, ticking every 30 s and immediately when the tab
      becomes visible. The timetable page reads "now" only from it (except `selectedDate` init and the "today" button).
- [x] Lesson width depends only on its duration and `pxPerMinute`, which is clamped to 2–3.5 px/min and recomputed on
      resize. A timetable with two lessons doesn't stretch across the screen.
- [x] No two visible time labels overlap. Hidden labels keep their (weaker) line.
- [x] The orange now line with the time pill is visible in the current week within school hours, moves over time,
      doesn't block clicks, and the grid scrolls to it once after loading when it's off-screen.
- [x] Today's day is highlighted by full date, and the highlight, "Data jsou stará …", the "Aktualizovat" state and the
      week label update while the page stays open.
- [x] The week button shows `Minulý týden` / `Tento týden` / `Příští týden`, other weeks as before, with the date
      range in `title`.
- [x] Days without lessons show their `day_description`.
- [x] Lesson detail (click, animation, close) works as before.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

The human tests by hand afterwards: phone and desktop width, a class and a teacher with few lessons, previous / this /
next week, a week in another month, leaving the page open across a lesson boundary.

## Report
**Result:** done
**Branch:** agent/014-timetable-grid-and-clock (commits: 085b4f8, 3050f6e, 0e9459f, 4c7ecbb, 55bfb09, 60a9917, c7c8b6a, 8622e7e)

### What I did
- New [`clock.svelte.ts`](../web/src/lib/clock.svelte.ts): a shared `clock.now` built on `createSubscriber`. It ticks every 30 s, refreshes immediately on `visibilitychange` to visible, and stops the interval and listener when the last subscriber leaves. Outside a reactive context it returns a fresh `dayjs()`. When the first subscriber starts, the value is refreshed, so it is never old after returning from another page.
- [`+page.svelte`](../web/src/routes/timetable/+page.svelte):
  - **Fixed time scale:** `pxPerMinute = clamp((containerWidth − 48) / spanMinutes, 2, 3.5)`, using `bind:clientWidth` on the timetable container. That container has the same width as the scroll viewport and reacts to resizes. The lessons area of each day row has an explicit width `--grid-w` (`shrink-0`), and `min-w-300`, `flex-1` and the undefined `--timetable-max-w` are gone. `lesson.svelte` is unchanged: its percentages are relative to the fixed-width box.
  - **Two-tier time labels:** priority is the number of lesson starts and ends at that time, then time. Placement is greedy into tier 0 (`top-0`) or tier 1 (`top-5`), comparing label left edges clamped into the grid (32 px box, minimum gap 40 px). A hidden label keeps its line, starting below the header at `opacity-40`.
  - **Now line:** an orange line (`bg-orange-500`, `z-35`: above the lessons at z-30, below the sticky column at z-40 and the detail overlay), with an `HH:mm` pill in the header. The pill is clamped at the grid edges. The overlay is `pointer-events-none`. After each loaded timetable, the grid auto-scrolls once if the line is off-screen, putting it about 1/3 from the left. It uses `bind:viewportRef` of the shadcn `ScrollArea`.
  - **Today highlight** uses `isSame(clock.now, 'day')`. `dataAgeMinutes` (and with it the "Data jsou stará …" message and the "Aktualizovat" state) reads `clock.now`.
  - **Week button:** `Minulý / Tento / Příští týden`, other weeks as before, `title` with the date range, `whitespace-nowrap`.
  - **`day_description`** is shown for days without lessons: muted, vertically centered, from the left edge of the lessons area.
- Additions requested by the human after the first review:
  - The week range is shown in the shadcn tooltip ([`ui/tooltip`](../web/src/lib/components/ui/tooltip/), generated and formatted with prettier, no new dependencies) instead of the native `title`.
  - A day's `day_description` (days without lessons) is a purple pill across the whole day, clickable with a detail view like a lesson. It lives in the new component [`day-event.svelte`](../web/src/lib/components/day-event/day-event.svelte). In a week without lessons, the grid takes the available width.
  - The week button has a constant width (`w-50` / `lg:w-56`).
  - Fixed horizontal overflow of a grid that fits the screen. The day column grew past 40 px with dates like `15.12.`; it is now a fixed 48 px. The measured width is reduced by 4 px of rounding margin. At the human's request, lessons and the special-day pill no longer scale on hover (that also enlarged the scrollable area); they get a lighter background instead (`hover:bg-muted/80`, cancelled `hover:bg-green-900/80`, pill `hover:bg-purple-900/80`). That is why `lesson.svelte` changed.
- [`dayjs.ts`](../web/src/lib/dayjs.ts): `weekOffset` (diff in days / 7, rounded, which is DST-safe) and `weekRange`. [`czech.ts`](../web/src/lib/czech.ts): `relativniTyden`.

### Verification
- `pnpm -C web check` → 0 errors. 4 warnings in `google-button.svelte`, a file I didn't touch.
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK
- reviewer (additions) → no blocking findings. Check, lint and build were run again after the additions (OK, the same 4 warnings).
- reviewer → no blocking findings. I fixed its suggestion that `clock.now` could be old after resubscribing (4c7ecbb) and re-ran all three commands (OK).

### Decisions
- The available width is measured on the timetable container (`bind:clientWidth`) instead of a `ResizeObserver` on the viewport. Both have the same width, and the binding is simpler.
- Labels are positioned in pixels as their own elements, not as children of the lines. This makes it possible to clamp them at the grid edges and compute overlaps precisely.
- The now pill is drawn above the time labels (z-order) in the top row of the header, so it can cover the label at the current time. There is no room for a separate row in `h-10`.
- `dataAgeMinutes` is clamped to ≥ 0, because a clock shared with other subscribers can be up to 30 s behind the time of a freshly fetched timestamp.
- The auto-scroll is tied to the identity of the timetable object, so after "Aktualizovat" it scrolls again (only when the line is off-screen).
- `bg-orange-500` is used directly; no new variable in `app.css`.

- The special day is not drawn as a real `Lesson`. It would need a fake lesson (times, empty teacher, room and groups). `lesson.svelte` would show it as cancelled (green), and its detail view has rows for groups, teacher and room that would be empty. A separate `DayEvent` keeps the types honest; the cost is about 50 duplicated lines of the open/close animation.
- `onclick` of the "today" button is on `Tooltip.Trigger`, so bits-ui merges it with its own handler; on the `Button` after `{...props}` it would overwrite it.

### Not verified
- All runtime behaviour: the scale on phone and desktop, label placement with real data, the now line moving and the auto-scroll, refresh after returning to the tab, the week label fitting on 360 px, the description on holidays, and lesson detail (click, animation, close).

### Questions / notes
- The duplicated open/close animation in `lesson.svelte` and `day-event.svelte` could be extracted into a shared component (a refactor of `lesson.svelte`, outside this issue).
- A day that has both lessons and a `day_description` shows only the lessons (as before).
- If the pill covering the label at the current time bothers you, the header could be taller (out of scope for this issue, possibly 016).
