---
id: 018
title: "Web fixups: deck swipe on touch, detail animation in Firefox, cookies without cookieStore, google-button warnings"
status: review
base_branch: master
model_hint: sonnet
depends_on: [017]
---

## Context
Four independent small problems found while testing the redesign. Fix them before 016.

**1. The expanding detail doesn't animate open in Firefox.** `web/src/lib/components/expanding-detail/expanding-detail.svelte`
renders the card at the tile's rect (`preOpen`), moves it to `<body>` with `use:portal`, waits `tick()` and one
`requestAnimationFrame`, then sets `openStart`, which switches `left/top/width/height` (and their min/max) from px to the
centered size via `transition-all`. In Firefox the card appears directly in the open state: the new element hasn't had
its start styles computed yet when the classes change, so there is nothing to transition from. Closing works but
stutters: every frame animates layout properties (`left`, `top`, `width`, `height`, `min-*`, `max-*`) of a portal
element on top of a full-screen `backdrop-blur-lg` layer, which Firefox renders expensively.

**2. `cookieStore` breaks the app outside secure contexts and in older browsers.** The Cookie Store API exists only in
secure contexts (HTTPS or `localhost`) and only in recent browsers (e.g. Safari since 18.4). With `pnpm dev --host`
opened via a LAN IP the app throws `ReferenceError: cookieStore is not defined`. Uses:
`web/src/lib/api.svelte.ts` (`isAuthenticated`, `deleteSessionCookies`, a commented-out block),
`web/src/lib/components/header/header.svelte`, `web/src/routes/postauth/+page.svelte`,
`web/src/lib/components/require-turnstile/require-turnstile.svelte` (`set` of `cf_turnstile` with `expires` and
`domain: PUBLIC_COOKIE_DOMAIN`). The server sets `session` (HttpOnly) and `authenticated` (readable by JS) with
`domain` = `auth.cookie_domain`, see `server/.../routing/GoogleAuthRouting.kt`.

**3. `pnpm -C web check` reports 4 warnings in `web/src/lib/components/google-button/google-button.svelte`.** They
have been listed as known failures in every issue since 014 and show up in every report. Fix them so `check` is clean.

**4. The deck's drag / swipe doesn't work on touch screens.** With a mouse it works. On an Android phone (Chrome via
`adb reverse`): the finger moves, nothing happens for a few px, then the card jerks and falls back onto the pile.
Cause (confirmed on the phone: one drag logs `lostpointercapture` first on a `<span>` inside the lesson tile, then on
the deck itself at release), in `web/src/lib/components/lesson-stack/lesson-stack.svelte`: for touch, the browser implicitly
captures the pointer to the element under the finger (here a `<span>` inside the lesson button). After `DRAG_START_PX`, the deck calls
`deckRef.setPointerCapture(e.pointerId)`, so that element loses the capture and gets `lostpointercapture`. That event
bubbles to the deck, and `handleLostPointerCapture` doesn't check its target: it treats it as the deck losing the
pointer, clears `pointerStart` and the drag springs back. A mouse has no implicit capture, which is why it works on the
desktop.

## Goal
The deck can be dragged and swiped on a touch screen, the detail opens and closes smoothly in Firefox and Chromium,
the app runs without the Cookie Store API, and `pnpm -C web check` reports 0 errors and 0 warnings.

## Scope
- `web/src/lib/components/expanding-detail/expanding-detail.svelte` (and `lesson.svelte`, `day-event.svelte`,
  `lesson-stack.svelte` only if the props of `ExpandingDetail` have to change)
- `web/src/lib/components/lesson-stack/lesson-stack.svelte` (pointer handling only)
- New `web/src/lib/cookies.ts`
- The files with `cookieStore` listed above
- `web/src/lib/components/google-button/google-button.svelte`
- This issue file (report)

## Out of scope
- Look, timing and size of the detail (300 ms, easing, final size, backdrop look), and the deck's own card animations.
- Server, cookie names, cookie attributes set by the server.
- Making `pnpm dev --host` work end-to-end via a LAN IP (Google OAuth doesn't accept private IPs as redirect URIs; the
  human tests on a phone through `adb reverse`, where the origin is `localhost`).
- The look of the Google button (it follows Google's branding guidelines).
- 016 (login page layout included).

## Design / decisions

**1. Detail animation (FLIP).**
- Render the card directly in its final, open geometry (centered, `expandedClass` size) and animate only `transform`
  (translate + scale) and `opacity`, which run on the compositor:
  - Open: measure the final rect, set `transform` so the card covers the tile's rect (`translate(dx, dy) scale(sx, sy)`,
    `transform-origin: top left`) with transitions off, force a style flush (read `getBoundingClientRect()` or
    `offsetWidth` of the card), then turn the transition on and set `transform: none`.
  - Close: the reverse, back to the tile's rect as it is at close time (measure it again; the grid may have scrolled).
    Keep the tile hidden until the card has arrived, as now.
- The border is scaled with the card during the 300 ms; that's acceptable. The content stays invisible until the card is
  open (as now) and fades out before the close starts.
- Whatever the technique, the start state must be committed (style flush) before the end state is set. A single
  `requestAnimationFrame` after `tick()` is not enough in Firefox.
- Keep `DETAIL_DURATION`, the easing, the backdrop, Escape, backdrop click, X button and `prefers-reduced-motion`
  handling (if there is none today, with reduced motion just fade).
- If the backdrop blur is still the cause of stutter in Firefox after the FLIP change, you may lower it
  (e.g. `backdrop-blur-sm`). Say so in the report.

**2. `src/lib/cookies.ts`.** A small synchronous wrapper over `document.cookie`:

```ts
export function getCookie(name: string): string | null;
export function setCookie(name: string, value: string, opts: { expires?: Date; domain?: string; path?: string }): void;
export function deleteCookie(name: string, opts?: { domain?: string; path?: string }): void;
```

- Encode / decode values with `encodeURIComponent` / `decodeURIComponent`. `path` defaults to `/`.
- `deleteCookie('authenticated')` must remove the cookie the server sets, so pass `domain: PUBLIC_COOKIE_DOMAIN`
  and `path: '/'` (check the server code for the exact attributes). If browsers treat `domain=localhost`
  specially, also delete without `domain`; note in the report what you did.
- Replace every `cookieStore` use, including the commented-out block in `api.svelte.ts` (delete it or rewrite it with
  the helper). `header.svelte`'s `{#await cookieStore.get(...)}` becomes a plain synchronous read (keep it reactive
  enough that the header is correct after login/logout navigation, as it is now).
- After the change there is no `cookieStore` anywhere in `web/src`.

**3. `google-button.svelte`.** Fix the 4 warnings without changing the rendered button: keep the markup structure
and CSS that produce Google's look. Typical causes are block elements (`<div>`) inside `<button>` (use `<span>` with
the same classes, `display` already comes from the CSS), a missing `type="button"`, and unused CSS selectors. Read the
actual warnings first. Don't silence them with `svelte-ignore` unless a warning can't be fixed without changing the
look; then say which and why in the report.

**4. Deck drag on touch.**
- `handleLostPointerCapture` reacts only to the deck's own capture (`e.target === deckRef`); a child's lost implicit
  capture is ignored. Check the other pointer handlers for the same mistake (events bubbling from children).
- When the drag starts, the card must not jump by `DRAG_START_PX`: either measure the offset from the point where the
  drag started, or keep the current behaviour if the jump is not visible. Your choice; say which in the report.
- If the target check is not enough (you can reason about it but not run a phone), the fallback is: for
  `pointerType === 'touch'`, keep `touch-action: pan-x` and additionally call `preventDefault()` on `touchmove`
  (listener with `{ passive: false }`) once the gesture is recognised as vertical. Add it only if you find a concrete
  reason in the code; don't stack workarounds blindly.
- Taps on a lesson in the deck still open its detail, and a horizontal swipe still scrolls the grid.

## Acceptance criteria
- [ ] The detail (lesson, day event, and any other user of `ExpandingDetail`) animates open and closed by
      `transform` / `opacity` only, with the start state committed before the transition. Timing and final look
      unchanged.
- [ ] No `cookieStore` in `web/src`; `lib/cookies.ts` is used instead. Login state detection, logout, the postauth
      check and the Turnstile cookie work as before.
- [ ] `pnpm -C web check` → 0 errors, 0 warnings. The Google button looks the same.
- [ ] A bubbling `lostpointercapture` from a child no longer cancels the deck's drag; the drag works the same for touch
      and mouse, and a tap still opens the lesson detail.

## Verification
```bash
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: `pnpm -C web check` reports 4 warnings in `google-button.svelte` (fixed by this issue).

The human tests by hand afterwards: dragging and swiping the deck on an Android phone (start the touch on a lesson and
on the empty part of a card), opening and closing a lesson, a day event and a deck lesson in Firefox and Chrome
(desktop and Android via `adb reverse`), login, logout, the Turnstile page.

## Report
<!-- filled in by the agent according to issues/README.md -->

**Result:** done
**Branch:** agent/018-web-fixups (commits: 699bcf3, e86d3b8, 82ab0db, e8edf10, aca2f19, 0b4b43f, f7f7b99, ea77810, 796a340)

### What I did
- **Deck on touch** ([lesson-stack.svelte](../web/src/lib/components/lesson-stack/lesson-stack.svelte)): `handleLostPointerCapture` now ignores events whose target is not the deck, and events for other pointer ids. The other handlers (`pointerdown/move/up/cancel`) were fine: they match on `pointerStart.id`, and children bubbling the same pointer is exactly what they should see. The drag offset is now measured from the point where the drag is recognised (`dragOriginY`), so the card no longer jumps by `DRAG_START_PX`. The `touchmove` fallback was not added: there is no concrete reason for it in the code. `touch-pan-x` already stops the browser from taking vertical moves.
- **Detail FLIP** ([expanding-detail.svelte](../web/src/lib/components/expanding-detail/expanding-detail.svelte)):
  - The card is rendered directly in its open geometry (`fixed inset-0 m-auto` + `expandedClass`). On open, after `tick()`, the code measures it and sets `translate(..) scale(..)` with `transform-origin: top left` and the transition off. It forces a style flush (`getBoundingClientRect()`), then turns the transition on and sets `transform: none`. Only `transform` and `opacity` are animated.
  - Close: the content fades out (100 ms, as before), then the tile is measured again and the card morphs back (300 ms).
  - After the human's first test (corners were square during the morph, then cut to round at the end), the morph runs through the Web Animations API (`element.animate`, 17 sampled keyframes, the same easing applied to the whole animation). Each keyframe divides the per-corner radius by the current scale (as elliptical `rx ry` radii). The corners therefore look exactly like the tile's when collapsed, including its flat sides next to a neighbour, and like `rounded-lg` when open. Animating `border-radius` costs a repaint of the card each frame, but no layout. This is a deliberate exception to "transform / opacity only", needed to keep the corners right.
  - At the human's request the border is counter-scaled the same way: each side's width is divided by the scale on its axis, blending from the tile's borders (including the 1 px sides next to a neighbour) to the open card's 2 px. A changing border width relays out the card's (invisible) content every frame. `contain-layout` on the card keeps that relayout inside the card.
  - At the human's request the open lesson card has the full 2 px border on every side: [lesson.svelte](../web/src/lib/components/lesson/lesson.svelte) no longer passes the tile's shared-side `border-l` / `border-r` (or the rounding, which `rounded-lg` already covers) in `cardClass`. Only the tile has the thinner shared sides, and the morph blends between the two.
  - With `prefers-reduced-motion` the card only fades.
  - Escape, backdrop click, the X button, `DETAIL_DURATION` and the easing are unchanged. The `!` sizes in the default `expandedClass` are no longer needed (there are no inline sizes to override), so I removed them.
  - The tile now stays mounted while the detail is open. It is hidden by a `display: contents` wrapper with `visibility: hidden`, so it can be measured again at close time.
  - The backdrop (`backdrop-blur-lg`, same look) is now mounted only while the detail is open. Before, every lesson and day event kept its own full-screen blurred layer in the DOM at opacity 0. That is a likely cause of the Firefox slowness, so I didn't lower the blur.
- **Cookies**: new [cookies.ts](../web/src/lib/cookies.ts) (`getCookie` / `setCookie` / `deleteCookie` over `document.cookie`, `encodeURIComponent`, `path` defaults to `/`, `secure` on HTTPS). It replaces `cookieStore` in `api.svelte.ts`, `header.svelte` (synchronous read when the header mounts; every page mounts its own header, so the behaviour is the same as the old `{#await}`), `postauth/+page.svelte` (now calls `deleteSessionCookies()`) and `require-turnstile.svelte`. I deleted the commented-out `beforeRequest` block together with the empty `beforeRequest` array. `grep cookieStore web/src` finds nothing.
- **Google button**: the 4 warnings were "also define the standard property" warnings. I added `user-select: none` and `appearance: none` next to the prefixed versions. The markup is unchanged, and I used no `svelte-ignore`.

### Verification
- `pnpm -C web check` → 0 errors, 0 warnings (the 4 known google-button warnings are gone)
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK
- reviewer → no blocking findings. I fixed the stale comment it flagged (0b4b43f). The other suggestions are under Questions / notes.

### Decisions
- Drag start: the offset is measured from the drag-start point (no jump) instead of keeping the 8 px jump. A flick now needs `FLICK_MIN_PX` measured after the start threshold, which makes it slightly stricter.
- `deleteSessionCookies` deletes `authenticated` twice: once with `domain: PUBLIC_COOKIE_DOMAIN, path: '/'`, which matches the server's cookie (`GoogleAuthRouting.kt`), and once host-only. A cookie with `domain=localhost` and a host-only one are separate cookies, so deleting both covers either. The old `cookieStore.delete('authenticated')` had no domain and most likely never removed the server's domain cookie.
- `cf_turnstile` is now set with the browser's default `SameSite` (Lax) instead of the Cookie Store default (Strict). It is sent only to our own API, so this makes no difference.
- The backdrop is mounted only while the detail is open (see above). This is a performance change; the look is the same.

### Not verified
- Everything at runtime: deck drag and swipe on an Android phone (starting on a lesson and on an empty part of a card), taps opening a lesson from the deck, horizontal grid scroll, the detail opening and closing in Firefox and Chrome, login, logout, postauth, and the Turnstile cookie.

### Questions / notes
- Already true before this change: focus is not returned to the tile after the detail closes, and the page can still scroll under an open detail.
