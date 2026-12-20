# Web (`web/`)

SvelteKit 2 as a pure SPA: `adapter-static` with `fallback: 'index.html'`, `src/routes/+layout.ts` has `ssr = false`.
There is no server-side code – don't use `+page.server.ts`, `+server.ts` or `hooks.server.ts` files.

Verification: the pnpm commands from the "Verification" section of the root `CLAUDE.md` (run them from the repo root).
Formatting changed files: `pnpm -C web exec prettier --write <files>`. `pnpm format` would reformat the whole project.

## Stack and versions

| Library | Watch out for |
|---|---|
| Svelte 5 | **Runes only**: `$state`, `$derived`, `$effect`, `$props` (not `export let`, `$:` or `createEventDispatcher`). Events as callback props (`onclick`, not `on:click`). |
| Tailwind CSS 4 | Configuration is in `src/app.css` (`@theme` etc.). There is no `tailwind.config.js`; don't create one. |
| shadcn-svelte | Components in `src/lib/components/ui/` are generated. Don't write them by hand or edit them unless the issue asks for it. |
| TypeScript (`strict`) | No `any` without a reason. |
| ESLint (flat config) | `eslint.config.js`. Unused variables must start with `_`. |
| ky 2 | HTTP client, the `api` instance in `src/lib/api.svelte.ts` (option `prefix`, not `prefixUrl`). |

### Adding a shadcn component

In `web/`: `pnpm dlx shadcn-svelte@latest add <name...> -y`, then `pnpm exec prettier --write src/lib/components/ui`. Never `-o`.  
If the CLI fails, stop and report. Don't write the component by hand.  
The shadcn CLI asks whether to overwrite dependencies even when ran with the `-y` argument. Always answer "no".

## Structure

| Path | Contents |
|---|---|
| `src/routes/` | Pages: `/` , `/login`, `/postauth`, `/invite/[token]`, `/profile`, `/timetable`. `privacy/_+page.svelte` is disabled on purpose (underscore). |
| `src/lib/api.svelte.ts` | All communication with the server. Add a new API call here as a function; don't call `fetch`/`ky` directly from components. |
| `src/lib/components/` | Custom components, each in its own folder `name/name.svelte` (kebab-case). `ui/` = shadcn. |
| `src/lib/czech.ts` | Declension of Czech words by number (`dny4pad`, `hodiny4pad`, …). Use it; don't build the word forms by hand. |
| `src/lib/dayjs.ts` | Configured dayjs (ISO weeks) + converting week ↔ query string. For anything with weeks import dayjs from here (`$lib/dayjs`), otherwise the `isoWeek` plugin would be missing. |
| `src/types/` | Hand-written TypeScript types of server responses (alias `$types`). Keys in `snake_case` exactly as in the server DTOs. |

## Conventions

- Prettier: tabs, single quotes, no trailing comma, width 100. A plugin handles Tailwind class order.
- Public environment variables via `$env/static/public` (`PUBLIC_API_URL`, `PUBLIC_COOKIE_DOMAIN`, `PUBLIC_TURNSTILE_KEY`).
  Add a new variable to `web/.env.example` as well.
- UI texts are in Czech, including error messages for users (toasts via `svelte-sonner`). There is no i18n yet.
- Icons from `@lucide/svelte`.
- When the shape of a server response changes, update the types in `src/types/` and every place that uses them.
