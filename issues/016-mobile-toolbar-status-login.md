---
id: 016
title: "Timetable redesign 3/3: mobile toolbar with a picker drawer, status messages, login page"
status: in-progress
base_branch: master
model_hint: sonnet
depends_on: [018]
---

## Context
This is the last of the timetable redesign issues (014, 015, 017 and 018 are done). It is about space, clarity and
polish on phones.

**Mobile toolbar.** On `/timetable` below the `lg` breakpoint, the page stacks these from the top:
1. the shared `Header` (logo, "Rozvrh" link, profile menu),
2. up to three rows of controls: the school select (only with ≥ 2 schools), the type buttons with the combo, and the
   week buttons with "Aktualizovat",
3. the data-age line.

Together they take a large part of a phone screen. Every pixel the grid gets back makes the day rows taller, so fewer
windows turn into decks (`maxParallelRows` is computed from the row height). More controls are coming (permanent vs.
actual timetable, filtering), and the current layout has no room for them.

Agreed design (the author approved a mockup):
- **Top bar:** logo `B` · week navigation · profile menu.
- **Bottom bar:** a full-width button saying in words what is shown (`Třída 4.A`, `Vyučující Jana Nováková`,
  `Místnost 204`) · "Aktualizovat" as an icon.
- **Picker drawer:** tapping the button opens a bottom drawer with the labelled choices (school, timetable type,
  searchable list). Future options go there as new rows, so the bars never grow.

The drawer slides up from the button that opened it. The selection button gets almost the full width, so long teacher
names fit. Desktop keeps its inline toolbar.

**Status messages.** Error and empty states are ad hoc and look bad:
- `require-connection.svelte` shows a floating red box (`w-[90%] min-h-1/2`). It is small on desktop, and on a phone
  the API URL overflows it.
- `/timetable` shows "no schools" and "schools failed" as bare `<p>`s, and has its own block for a missing timetable.

**Login page.** `routes/login/+page.svelte` places the tabs with `mt-[10%] w-5/6 max-w-150`. They aren't vertically
centered, the card is too wide on desktop, and the Google button is small.

Also: the class type button says `Třida`. It is a typo for `Třída`.

**Use shadcn-svelte components; don't hand-build what exists.** Installed today in `src/lib/components/ui/`: avatar,
button, button-group, card, command, dialog, dropdown-menu, input, input-group, popover, scroll-area, select,
separator, skeleton, sonner, tabs, textarea, tooltip. This issue adds:

| Component | Replaces / used for |
|---|---|
| `drawer` (needs `vaul-svelte@next`) | the mobile picker drawer (drag down to close, native feel), as in the shadcn "responsive dialog" pattern |
| `toggle-group` | the type buttons (today a `ButtonGroup` of `Button`s with a `bg-muted!` hack), on mobile and desktop |
| `empty` | the four status messages (instead of a custom component) |
| `field` (+ `label` if `field` pulls it in) | the labelled sections in the drawer |

Install them with the CLI, run in `web/`:

```bash
pnpm dlx shadcn-svelte@latest add drawer toggle-group empty field -y
pnpm exec prettier --write src/lib/components/ui
```

`-y` skips the confirmation prompt (the sandbox can't answer it). Never pass `-o` / `--overwrite`: components that
already exist (e.g. `separator`, `button`) must not be regenerated; if the CLI reports one as skipped, that's correct.
If the CLI fails (network, registry), stop and report it instead of writing the components by hand. Don't edit the
generated files beyond `prettier --write`. The new dev dependency `vaul-svelte@next` that the CLI adds is
approved.

Read before you start:
- `web/src/routes/timetable/+page.svelte`: the toolbar part, the status blocks, the combo (`Popover` + `Command`) and
  `MIN_DATA_AGE_MINUTES`
- `web/src/lib/components/header/header.svelte` and `web/src/lib/components/logo/logo.svelte`
- `web/src/lib/components/require-connection/require-connection.svelte`
- `web/src/routes/login/+page.svelte` and `web/src/lib/components/google-button/google-button.svelte`
- `web/src/lib/components/require-turnstile/require-turnstile.svelte`
- `web/src/app.html` (the viewport meta)
- The shadcn-svelte docs for Drawer, Toggle Group, Empty and Field

## Goal
On a phone, the timetable page has one slim bar at the top (week) and one at the bottom (what is shown, refresh), and
all choices live in a labelled drawer that can grow with future features. All error and empty states use shadcn
`Empty`. The login page is centered and readable on both phone and desktop.

## Scope
- `web/src/routes/timetable/+page.svelte`
- New components in `web/src/lib/components/timetable-controls/` (see design 2)
- `web/src/lib/components/header/header.svelte` (extract the profile menu)
- New `web/src/lib/components/user-menu/user-menu.svelte`
- `web/src/lib/components/require-connection/require-connection.svelte`
- `web/src/routes/login/+page.svelte`
- `web/src/app.html`, only if the viewport meta needs `viewport-fit=cover`
- Generated: `web/src/lib/components/ui/{drawer,toggle-group,empty,field,label}/`, `web/package.json`, `web/pnpm-lock.yaml`
- This issue file (report)

## Out of scope
- Short school names (long names are truncated for now).
- Filtering, permanent timetables, a "recent selections" list. The drawer only has to make room for them.
- The desktop (`lg` and up) toolbar layout, beyond swapping the type buttons for `ToggleGroup` and the `Třída` typo.
- The grid, time header, now line, decks and lesson detail.
- Other pages (`/`, `/profile`, `/invite`, `/postauth`), beyond the shared components they already use.
- The Google button's look and the Turnstile page's content.
- Server and API.

## Design / decisions

**1. Profile menu as its own component.** Move the authenticated / unauthenticated part of `header.svelte` (profile
dropdown or the "Přihlásit se" button) into `user-menu.svelte`. `Header` uses it and looks the same as before.

**2. Shared controls, `src/lib/components/timetable-controls/`.** The pieces both the desktop toolbar and the mobile
drawer use. The state stays in `+page.svelte` and is passed in with `bind:` props or callbacks.
- `school-select.svelte`: the existing `Select` of schools (rendered only with ≥ 2 schools). In the list, long names
  wrap instead of being cut off. The trigger truncates.
- `type-toggle.svelte`: `ToggleGroup` with `type="single"` and the items `Třída` / `Vyučující` / `Místnost`, with
  text labels. Don't let the user deselect everything: ignore an empty value.
- `entity-command.svelte`: the `Command` with search (`Vyhledat...`), the `Nenalezeno.` empty text, the items and the
  check mark, as in today's combo (including the muted room name). On desktop it sits inside the existing `Popover`
  (the shadcn combobox pattern). In the drawer it is rendered inline, and its list scrolls inside the drawer.
- `timetable-picker.svelte`: the drawer content, built from the pieces above with `Field`s and labels in this order:
  `Škola` (only with ≥ 2 schools), `Rozvrh` (the type toggle), then a field labelled with the current type
  (`Třída` / `Vyučující` / `Místnost`) holding the inline `entity-command`.

**3. Mobile layout of `/timetable` (below `lg`).** Don't render `Header` here. From `lg` up, `Header` and the toolbar
stay as now. Below `lg`:

- **Top bar:** `Logo` (`B`, a link to `/`, small enough for the bar) · the week `ButtonGroup` taking the remaining width
  (`‹`, label, `›`; the label keeps its tooltip with the date range and its click on today) · `UserMenu`.
- **Grid:** unchanged. It takes all the height between the bars.
- **Bottom bar:**
  - **Data-age line:** with ≥ 2 schools, the school name goes first: `Gymnázium Jana Keplera · Data jsou stará 12 minut`.
    The name is truncated and the age text never is.
  - **Picker button:** an outline `Button` with `flex-1 min-w-0`. The type name is muted, the entity is in a medium
    weight (`Třída` **`4.A`**), then a `ChevronUpIcon`. The entity is the class abbreviation, the teacher's full name,
    or the room abbreviation. It is truncated, never wrapped.
  - **"Aktualizovat":** icon only (`RotateCwFadingClockIcon`), `aria-label` and `title` `Aktualizovat`, same disabled
    logic as now.
  - Keep skeletons where today's toolbar has them, in the new sizes.
- **Drawer:** the picker button opens a `Drawer` holding `timetable-picker`.
  - It has a `Drawer.Title` `Výběr rozvrhu` (it may be visually hidden but must exist for accessibility).
  - It is at most ~85 % of the viewport height, with the list scrolling inside it.
  - Choosing an entity applies it and closes the drawer. Changing the school or the type doesn't close it (the list
    switches to the new type).
  - Don't autofocus the search input when the drawer opens: the on-screen keyboard would cover the list.
- **Viewport and safe area:** the page height follows the dynamic viewport (`h-dvh` or equivalent) so that the mobile
  browser's UI doesn't hide the bottom bar. The bottom bar is padded with `env(safe-area-inset-bottom)`. Add
  `viewport-fit=cover` to the viewport meta in `app.html` if `env()` needs it.
- **Width:** everything fits a 360 px wide viewport without wrapping or horizontal overflow, with the longest week label
  (`Příští týden`).

**4. Desktop (`lg` and up).** Same layout as now. Use `school-select`, `type-toggle` (text labels) and
`entity-command` inside the existing `Popover`. A future option then only has to be added to the shared pieces once.

**5. Status messages with `Empty`.** Use `Empty.Root` / `Header` / `Media variant="icon"` / `Title` / `Description`
/ `Content`, centered in the available area. Long words and URLs wrap (`break-words`; use `break-all` for URLs). The
error variants color the icon and title with the destructive color, set through classes on the parts. Don't edit the
generated component.

| Where | Icon | Title | Description / action |
|---|---|---|---|
| `require-connection.svelte` | `ServerOffIcon`, error | `Nepodařilo se spojit se serverem` | `Zkuste to prosím za chvíli znovu.` and the API URL as a small muted link · button `Zkusit znovu` (`location.reload()`) |
| `/timetable`, no schools | `SchoolIcon` | `Nemáte přístup k žádné škole` | `Přístup ke škole přidává správce.` |
| `/timetable`, schools failed | `TriangleAlertIcon`, error | `Školy se nepodařilo načíst` | button `Zkusit znovu` (`location.reload()`) |
| `/timetable`, timetable missing | `CalendarXIcon` | `Tenhle rozvrh bohužel nemáme ˘︿˘` | `Zkuste to znovu později.` |

`require-connection` covers the whole viewport (fixed, opaque page background, above everything) instead of the
floating red box, so the half-loaded page underneath doesn't show through.

**6. Login page.**
- The content (tabs and card) is centered vertically and horizontally between the header and the footer, with
  `w-full max-w-sm px-4`. Keep the existing `Tabs` and `Card`.
- The Google button fills the card's width. Style its wrapper and don't change `google-button.svelte`.
- Below the button, a short muted note: `Přihlásit se může jen pozvaný uživatel. Použijte Google účet s e-mailem, na
  který vám přišla pozvánka.`
- The disabled `Bakaláři účtem` tab stays.
- No horizontal overflow at 360 px. This includes the Turnstile page that wraps the login: check its widths and fix
  only overflow, not its content.

**7.** Fix the typo `Třida` → `Třída`.

## Acceptance criteria
- [ ] `drawer`, `toggle-group`, `empty` and `field` are added with the shadcn CLI and are unmodified apart from
      formatting. No hand-built replacement for any of them exists.
- [ ] Below `lg`, `/timetable` has no `Header`. It has a top bar (logo, week, profile), the grid, and a bottom bar (the
      data-age line with the school name when there are ≥ 2 schools, the picker button and refresh).
- [ ] The picker button names the type and the entity in words. It opens a `Drawer` with `Škola` (≥ 2 schools),
      `Rozvrh` (`ToggleGroup`) and the searchable list. Choosing an entity closes the drawer; changing the school or
      the type doesn't. The search input isn't autofocused.
- [ ] The bottom bar stays visible above the mobile browser UI (dynamic viewport height, safe-area padding). There is
      no wrapping or horizontal overflow at 360 px.
- [ ] From `lg` up, the page looks as before, except that the type buttons are a `ToggleGroup` and the typo is fixed.
      The desktop toolbar and the drawer use the same `timetable-controls` pieces.
- [ ] `user-menu.svelte` is used by `Header` and by the mobile top bar.
- [ ] The four states in the table use `Empty`. `require-connection` covers the page, and its URL wraps on a phone.
- [ ] The login content is centered and at most `max-w-sm` wide. The Google button fills the card, the invitation note
      is shown, and nothing overflows horizontally at 360 px.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

Afterwards the human tests by hand at 360 px, on a phone via `adb reverse` and on desktop. The cases are: one school
and two schools, every timetable type, switching weeks, refresh, opening and closing the drawer (including by dragging
it down), the server stopped (connection error), and the login page.

## Report
<!-- filled in by the agent according to issues/README.md -->
