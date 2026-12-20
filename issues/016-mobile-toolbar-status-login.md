---
id: 016
title: "Timetable redesign 3/3: mobile toolbar with a picker drawer, status messages, login page"
status: review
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
**Result:** done
**Branch:** agent/016-mobile-toolbar-status-login (commits: 5897d7a, 825ea0d, 2e88487, 12d3905,
d4fbf7e, e31d110, fb1c170, b9a75a3, 20cb65d, 2293b1b, 6696a64, fca905b, 1c83f81, 82261c7 + the report)

The mobile layout differs from design 3: after trying it, the author moved everything to the top and the drawer opens
from the top (see "Changes to the design"). At the author's request the history was rewritten afterwards: the design
iterations are squashed, and the fixes and the larger steps stay separate commits.

### What I did
- **shadcn components:** added `drawer`, `toggle-group` (+ `toggle`), `empty` and `field` (+ `label`) with the CLI,
  then ran `prettier --write`. The CLI added `vaul-svelte@1.0.0-next.7`.
- **Profile menu:** [`user-menu.svelte`](../web/src/lib/components/user-menu/user-menu.svelte) holds the profile dropdown
  and the "Přihlásit se" button, moved from [`header.svelte`](../web/src/lib/components/header/header.svelte), which now
  uses it.
- **Shared controls,** [`timetable-controls/`](../web/src/lib/components/timetable-controls/):
  - `school-select`: long names wrap in the list, the trigger truncates.
  - `type-toggle`: a `ToggleGroup`; an empty value is ignored through a function binding. It exports
    `TIMETABLE_TYPE_LABELS`.
  - `entity-command`: the old combo's `Command`.
  - `timetable-picker`: the `Field`s `Škola` / `Rozvrh` / the current type, with the list scrolling inline.
- **[`/timetable`](../web/src/routes/timetable/+page.svelte):**
  - The layout is chosen with the existing `isLg` `MediaQuery`, so `Header` and `UserMenu` are never rendered twice.
  - Below `lg` there is no `Header`. A three-row top menu (a 3-column grid) sits above the grid:
    1. logo `B` · week · `UserMenu`;
    2. the picker button (from under the logo to the week selector's right edge) · refresh, an `icon-lg` icon
       button like the profile one;
    3. school (with ≥ 2 schools) · data age.
  - The picker button opens a top `Drawer` positioned under the menu (inline `top`, height `85dvh` minus the
    measured menu height). It covers only part of the timetable. Its height is fixed, so switching the type doesn't
    resize it while the list loads. `Drawer.Title` is `sr-only`, `onOpenAutoFocus` is prevented, and choosing an
    entity closes it.
  - Only the handle drags the drawer (the picker is wrapped in `data-vaul-no-drag`).
  - While the drawer is visible, the menu is raised above its overlay (`z-60 pointer-events-auto`). The picker button
    toggles the drawer, and the drawer closes when the viewport reaches `lg`.
  - The page is `h-dvh` and padded with the safe-area insets.
  - From `lg` up the layout is as before, using `SchoolSelect`, `TypeToggle` and `EntityCommand` in the `Popover`.
  - The week navigation and the refresh logic are a snippet and a function shared by both layouts.
  - The "no schools", "schools failed" and missing-timetable states use `Empty`, and the `Třida` typo is fixed.
- **Connection error,** [`require-connection.svelte`](../web/src/lib/components/require-connection/require-connection.svelte):
  a full-page `Empty` (`fixed inset-0 z-100 bg-background`) with the URL in `break-all` and a `Zkusit znovu` button.
- **Login,** [`login/+page.svelte`](../web/src/routes/login/+page.svelte): the content is centered in `main`
  (`w-full max-w-sm px-4`). The Google button fills the card through its wrapper (`*:w-full! *:max-w-none!`) and the
  invitation note is shown.
- **[`app.html`](../web/src/app.html):** added `viewport-fit=cover`. Without it, `env(safe-area-inset-*)` is 0 on iOS.

### Changes to the design (agreed with the author during the work)
- The bottom bar was dropped and everything moved into the three-row top menu. `Aktualizovat` is an icon button
  again, and the gaps are `gap-3` / `px-3`.
- The drawer opens from the top, below the menu, instead of from the bottom. The generated component draws its drag
  handle only for bottom drawers, so the page adds a plain handle bar at the drawer's bottom edge.
- Weeks other than the previous, current and next one are labelled `Týden 49/2026` on mobile too. The word used to be
  hidden below `lg`, and the top menu now has room for it.
- The logo takes only the first row (option A of the ones discussed). The picker button starts under it, which gives
  long teacher names more room.

### Verification
- `pnpm -C web check` → OK (0 errors, 0 warnings)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK, no warnings
- check and lint also passed at each intermediate mobile commit after the history rewrite. The final `web/` tree is
  identical to the one before the rewrite.
- reviewer → no blocking findings, on the first version (bottom bar). I applied its suggestion to close the drawer at
  `lg` (20cb65d). It wasn't run again on the later design changes.

### Decisions
- **shadcn CLI prompt:** `add ... -y` still asks whether to overwrite the existing `separator` (a dependency of `field`).
  I ran the CLI through a pseudo-terminal and answered the prompt. The per-component question defaulted to "Yes", so
  `separator` was regenerated. I restored it right away with `git checkout`, so it is unchanged in the diff.
- **`bits-ui` range:** the CLI raised it in `package.json` from `^2.19.4` to `^2.24.0`. The lockfile already resolved
  2.24.0, so the installed version didn't change. I kept the change because it is CLI output.
- **Dragging:** vaul decides between scrolling and dragging only correctly for bottom drawers. In the top drawer,
  scrolling the list moved it and a fling closed it, hence `data-vaul-no-drag` on everything except the handle.
- **Raising the menu:**
  - It isn't raised all the time, because the profile dropdown and the week tooltip (`z-50`) would open under it.
  - The visibility is tracked by an `{@attach}` on the drawer's content. bits-ui keeps the content mounted until its
    exit animation ends, however the drawer was closed.
  - vaul's `onAnimationEnd` didn't work for this: it fires only when vaul closes the drawer itself, and on a fixed
    timer. With it the menu stayed raised after the page closed the drawer, and dropped too early after a drag.
- **Picker button:** a plain `Button` toggling `drawerOpen`, not a `Drawer.Trigger`. `onInteractOutside` ignores it,
  so a tap closes the drawer instead of closing and reopening it. It is a skeleton while the options load, as the old
  combo was, but stays a button while the drawer is open.
- **`TimetableType` import:** the new controls import it from `routes/timetable/+page.svelte`, as `lesson.svelte`
  already does.
- **Small extras:**
  - I added `aria-label`s to the icon-only buttons (week arrows, profile, logo link).
  - The data-age line keeps its height while loading, so the menu doesn't jump.
  - On the login page, `h-svh` became `min-h-svh`, so the tall footer on phones doesn't overflow a fixed-height
    container.
- **`Empty` sizes:** the generated title uses `font-heading` at `text-sm`. The author found the messages too small,
  and the title even smaller than the description. The usages set `font-sans text-lg lg:text-4xl` on the title,
  `text-base lg:text-xl` on the description, and a larger icon (`size-12`, svg `size-6`), `max-w-md lg:max-w-4xl` and
  an `lg` button. Every title ends with `˘︿˘`. The generated component is unchanged.
- **Connection error details:** the local date, time and time zone of the failed check follow the API URL, separated
  by a dot (e.g. `19. 12. 2026 18:03:38 SEČ`).
- **Turnstile page:** the GIF is 191 px, the widget 300 px and the heading wraps, so it doesn't overflow at 360 px. I
  left it unchanged.

### Not verified
- Everything at runtime, especially:
  - the top menu at 360 px with `Příští týden` and a long teacher name;
  - the drawer: scrolling and flinging the list, dragging the handle, tapping the picker button and the week buttons
    while it is open;
  - the profile dropdown and the week tooltip after the drawer has been closed in each way;
  - the school `Select` opening above the drawer;
  - the search input not being focused when the drawer opens;
  - the safe area on an iPhone;
  - deselecting the active type in the `ToggleGroup` (it should stay selected);
  - the connection error page and the login page on a phone and on desktop.

### Questions / notes
- **`viewport-fit=cover` applies to every page.** On an iPhone in landscape, content can now reach under the notch on
  the left and right. Only `/timetable` handles the insets.
- **`CLAUDE.md` / `web/CLAUDE.md`:** the shadcn `add ... -y` command isn't fully non-interactive when a dependency
  already exists. The instructions should say how to answer "No" (or skip the dependency).
- **Heading font (outside the issue's scope, at the author's request, 2293b1b):**
  - `--font-heading` named `'Luckiest Guy'`, which was never loaded, so every `font-heading` fell back to the system
    font. The imported Abril Fatface was not used anywhere.
  - I removed `@fontsource/abril-fatface` and added `@fontsource/alfa-slab-one` (the author approved the dependency
    change). It is imported in `app.css`, and `--font-heading` is `'Alfa Slab One', serif`.
  - The font is heavy, so `font-bold` / `font-black` were removed from the texts using it (logo, footer `B`, loading,
    Turnstile heading).
  - The `Empty` titles use Lexend (`font-sans`) at the author's request.
  - The other shadcn titles (card, dialog, drawer) pick it up through `font-heading`. Their generated `font-medium`
    stays.
- **Day events (outside the issue's scope, at the author's request, fca905b):** the purple pill fills the available width
  even when the lessons span only a short part of the day (e.g. a teacher with one lesson every morning). The time
  scale and the lessons don't change. Not verified at runtime.
- **Remembered type (outside the issue's scope, at the author's request, 1c83f81):** `Třída` / `Vyučující` / `Místnost`
  is saved in `localStorage` (`last-type`), like the last school, and restored when the URL has no type. Not verified
  at runtime.
- **Full group names (outside the issue's scope, at the author's request, 82261c7):** in the lesson detail, a group
  abbreviation whose full name differs has a dotted underline (the convention of `<abbr title>`) and opens the name in
  a `Popover` on hover, tap or keyboard. It isn't a `Tooltip`, because bits-ui tooltips never open on touch. In
  `expanding-detail`, Escape already handled by a popover no longer closes the detail. The popover is `z-60`:
  its portal comes before the detail card in the body, so at the same `z-50` the card covered it. Not verified at
  runtime.
- **Whole-class note (outside the issue's scope, at the author's request, 82261c7):** a dim `(celá třída)` follows the full
  group name when `isWholeClassLesson` is true. Without a separate full name it follows the abbreviation in the
  detail. The helper only knows the class in class timetables, so teacher and room timetables never show the note. Not
  verified at runtime.
- **Future options:** filters and permanent vs. actual timetable can go into `timetable-picker` as new `Field`s. The
  top menu doesn't need to change.
