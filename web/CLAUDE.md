# Web (`web/`)

SvelteKit 2 jako čistá SPA: `adapter-static` s `fallback: 'index.html'`, v `src/routes/+layout.ts` je `ssr = false`.
Neexistuje žádný server-side kód – soubory `+page.server.ts`, `+server.ts` ani `hooks.server.ts` nepoužívej.

Ověření: pnpm příkazy ze sekce „Ověření“ v kořenovém `CLAUDE.md` (spouštěj z kořene repa).
Formátování změněných souborů: `pnpm -C web exec prettier --write <soubory>`. `pnpm format` by přeformátoval celý projekt.

## Stack a verze

| Knihovna | Verze | Na co si dát pozor |
|---|---|---|
| Svelte | 5 | **Jen runes**: `$state`, `$derived`, `$effect`, `$props` (ne `export let`, `$:` ani `createEventDispatcher`). Události jako callback props (`onclick`, ne `on:click`). |
| Tailwind CSS | 4 | Konfigurace je v `src/app.css` (`@theme` apod.). Žádný `tailwind.config.js` neexistuje a nevytvářej ho. |
| shadcn-svelte | 1.x (bits-ui 2) | Komponenty v `src/lib/components/ui/` jsou generované. Nepiš je ručně a needituj je, pokud to issue nechce. |
| TypeScript | 6, `strict` | Žádné `any` bez důvodu. |
| ESLint | 10, flat config | `eslint.config.js`. Nepoužité proměnné musí začínat `_`. |
| ky | 2 | HTTP klient, instance `api` v `src/lib/api.svelte.ts` (volba `prefix`, ne `prefixUrl`). |

## Struktura

| Cesta | Obsah |
|---|---|
| `src/routes/` | Stránky: `/` , `/login`, `/postauth`, `/invite/[token]`, `/profile`, `/timetable`. `privacy/_+page.svelte` je záměrně vypnutá (podtržítko). |
| `src/lib/api.svelte.ts` | Veškerá komunikace se serverem. Nové volání API přidej sem jako funkci, nevolej `fetch`/`ky` přímo z komponent. |
| `src/lib/components/` | Vlastní komponenty, každá ve vlastní složce `nazev/nazev.svelte` (kebab-case). `ui/` = shadcn. |
| `src/lib/czech.ts` | Skloňování českých slov podle čísla (`dny4pad`, `hodiny4pad`, …). Používej ho, neskládej tvary ručně. |
| `src/lib/dayjs.ts` | Nakonfigurovaný dayjs (ISO týdny) + převod týden ↔ query string. Pro cokoli s týdny importuj dayjs odsud (`$lib/dayjs`), jinak by chyběl plugin `isoWeek`. |
| `src/types/` | Ruční TypeScript typy odpovědí serveru (alias `$types`). Klíče ve `snake_case` přesně podle DTO serveru. |

## Konvence

- Prettier: taby, jednoduché uvozovky, bez trailing comma, šířka 100. Pořadí Tailwind tříd řeší plugin.
- Veřejné proměnné prostředí přes `$env/static/public` (`PUBLIC_API_URL`, `PUBLIC_COOKIE_DOMAIN`, `PUBLIC_TURNSTILE_KEY`).
  Novou proměnnou přidej i do `web/.env.example`.
- Texty v UI česky, včetně chybových hlášek pro uživatele (toasty přes `svelte-sonner`).
- Ikony z `@lucide/svelte`.
- Při změně tvaru odpovědi serveru uprav typy v `src/types/` a všechna místa, která je používají.
