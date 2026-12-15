---
id: 007
title: "Multischool: school selection in the web"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: [006]
---

## Context
The server is multi-school since issues 003–006. The web still works the single-school way and is broken against it:

- `web/src/routes/timetable/+page.svelte` loads the pickers from `GET /classes` and `GET /teachers`. Those endpoints no
  longer exist. Lists are now per school: `GET /schools/{schoolUuid}/classes` and `GET /schools/{schoolUuid}/teachers`.
- There is no notion of a school in the web at all. `GET /schools` returns the schools the user has access to
  (`[{ "uuid": "…", "name": "…" }]`, no ordering guaranteed). A user can have access to one or more schools, or none.
- The timetable endpoints `GET /classes/{uuid}/timetable/actual/{date}` and `GET /teachers/{uuid}/timetable/actual/{date}`
  are unchanged and identify the school by the class / teacher UUID.
- Since issue 005 the server answers **404** (not 422) for a class or teacher that doesn't exist or belongs to a school
  the user has no access to, and 404 for an unknown school.
- The page remembers the last picked class / teacher in `localStorage` (`last-class`, `last-teacher`). Class and teacher
  UUIDs are unique across schools, so a remembered value from another school is simply not in the current list.

Files to read: `web/CLAUDE.md`, `web/src/routes/timetable/+page.svelte`, `web/src/lib/api.svelte.ts`,
`web/src/types/*.d.ts`, `web/src/lib/components/ui/select/` (how the generated Select is used),
`server/src/main/kotlin/cz/jeme/bacache/model/answer/BacacheSchool.kt`.

## Goal
The user picks a school on the timetable page; classes and teachers come from that school. The school is part of the
URL, so a link to a timetable opens the same school. With one school there is no visible picker.

## Scope
- `web/src/routes/timetable/+page.svelte`
- `web/src/lib/api.svelte.ts`
- new file `web/src/types/school.d.ts`

## Out of scope
- The server (no endpoint changes).
- Room timetables (the "Místnost" button stays disabled).
- Other pages (`/`, `/profile`, `/login`, …) and the header.
- Generated components in `web/src/lib/components/ui/` (use them, don't edit them). No new dependencies.
- The look of the timetable grid itself and `lesson.svelte`.

## Design / decisions

### Types and API
- `web/src/types/school.d.ts`: `export interface School extends WithUuid { name: string; }` (`WithUuid` from `./generic`).
- In `api.svelte.ts` add three functions and use them from the page instead of inline `api.get(...)` calls:
  `fetchSchools(): Promise<School[]>` (sorted by `name` with `localeCompare`),
  `fetchSchoolClasses(schoolUuid): Promise<Class[]>` (sorted by `abbreviation`, as today),
  `fetchSchoolTeachers(schoolUuid): Promise<Teacher[]>` (sorted by `name`, as today).
  They throw on HTTP errors (the caller decides). The login redirect for an unauthenticated user stays in the page
  and happens once, before fetching schools (today it is duplicated in `fetchClasses` / `fetchTeachers`).

### URL and remembered state
- Query parameters: `school=<schoolUuid>`, then as today one of `class=<uuid>` / `teacher=<uuid>`, and `w=<week>`.
  The existing effect that writes query params also writes `school`.
- `localStorage`: `last-school` = last selected school UUID; `school-count` = number of schools from the last load (see "UI"). The last class / teacher is stored **per school**:
  `last-${schoolUuid}-${timetableType}`. The old keys `last-class` / `last-teacher` are no longer read or written.

### Selection rules
1. After the authentication check, load schools.
2. Selected school = the `school` query param if it is in the list, else `last-school` if it is in the list, else the first school.
3. Options for the timetable type are loaded for the selected school.
4. Selected class / teacher = the query param value if it is **in the loaded options**, else the remembered value for
   this school and type if it is in the options, else the first option. A value that isn't in the options is never
   used to request a timetable.
5. Changing the school: clear the options, the selected value and the timetable, then continue from step 3 for the new school.
   The timetable type and the selected week stay.
6. No schools (empty list): no pickers and no timetable request; show a centered message
   „Nemáte přístup k žádné škole.“ in the main area.
7. The existing behavior when a timetable request fails (fall back to the first option) stays.

### UI
- The school picker is the generated shadcn `Select` (`$lib/components/ui/select`), placed before the
  Třída / Vyučující / Místnost button group, showing the school name.
- Render it only when there are **two or more** schools. With one school it is selected automatically and not shown.
- Most users have exactly one school, so the picker must not cause a layout shift for them:
  - Store the number of schools from the last successful load in `localStorage` (`school-count`).
  - While schools are loading, render a `Skeleton` in the picker's place **only if** the stored `school-count` is 2 or more.
    Otherwise render nothing there. The skeleton has the same width as the picker.
  - So a one-school user never sees the picker's place appear or disappear. A multi-school user sees a shift only on the
    very first visit (nothing stored yet). That is accepted.
- The class / teacher combo keeps its existing skeleton while its options load.
- All new user-facing texts in Czech.

### Reactivity
The page drives loading with several `$effect`s and `untrack`. Make sure a change of the school triggers exactly one
options load and at most one timetable request, and that the URL-writing effect doesn't start a loop
(it must not write a URL that changes the state it reads). Prefer a clear order school → options → value → timetable
over adding more effects; small restructuring of the page's script for that is in scope.

## Acceptance criteria
- [ ] The page uses only `GET /schools`, `GET /schools/{schoolUuid}/classes|teachers` and the unchanged timetable endpoints; no call to `/classes` or `/teachers` lists remains.
- [ ] The URL contains `school`; opening a URL with `school` + `class`/`teacher` + `w` shows exactly that timetable.
- [ ] The selection rules 1–7 hold; a remembered or URL value that isn't in the current school's options is never requested.
- [ ] With one school no school picker and no picker skeleton is ever rendered (given `school-count` < 2 or unset); with none, the Czech message is shown and nothing else is requested.
- [ ] `fetchSchools`, `fetchSchoolClasses`, `fetchSchoolTeachers` live in `api.svelte.ts`; types in `src/types/school.d.ts`.
- [ ] Svelte 5 runes only, no new dependencies, generated `ui/` components unchanged.

## Verification
```bash
pnpm -C web install --frozen-lockfile
[ -f web/.env ] || cp web/.env.example web/.env
pnpm -C web check
pnpm -C web lint
pnpm -C web build
rg -n "'/classes'|'/teachers'|\"/classes\"|\"/teachers\"" web/src   # must be empty
```
Known failures on base branch: –

In "Not verified" list the scenarios the human has to click through: one school, two schools (switching, URL, remembered
values per school), no school, an old link without `school`, a link with a class from a school without access.

## Report
**Result:** done
**Branch:** agent/007-multischool-web (commits: cec57bd, 14f37cc)

### What I did
- Added `School` type in `web/src/types/school.d.ts`.
- Added `fetchSchools`, `fetchSchoolClasses`, `fetchSchoolTeachers` to `web/src/lib/api.svelte.ts`.
- Reworked the script of `web/src/routes/timetable/+page.svelte`: onMount (URL, auth check once, schools, school selection) → options effect (per school + type) → timetable effect; URL-writing effect also writes `school`. Per-school `last-${school}-${type}`, `last-school`, `school-count` in localStorage. School `Select` shown for 2+ schools, `Skeleton` only if stored `school-count` >= 2, Czech message when no schools.
- Request counters discard stale options / timetable responses (reviewer found the timetable race after a school/type change; fixed).

### Verification
- `pnpm -C web check` → OK (0 errors, 4 pre-existing CSS warnings in `google-button.svelte`)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK
- `rg` for `/classes`, `/teachers` list calls → empty
- reviewer → one blocking finding (stale timetable response), fixed; not re-run (one-line fix)

### Decisions
- If loading schools fails: toast + message „Školy se nepodařilo načíst.“ (not the "no access" message).
- If options fail to load or are empty, or a timetable fails for the first option, the "no timetable" screen is shown instead of an endless loader.
- The class/teacher from the URL is used only for the first options load.

### Not verified
- One school (no picker, no layout shift), two schools (switching, URL, values remembered per school), no school, an old link without `school`, a link with a class from a school without access (should fall back to a remembered/first option).

### Questions / notes
- The "Aktualizovat" button has no stale guard (pre-existing), so a school change during an update can briefly show the old timetable.

