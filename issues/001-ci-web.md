---
id: 001
title: Opravit CI pro web a přidat do něj lint
status: blocked
base_branch: master
model_hint: haiku
depends_on: []
---

## Kontext
Workflow `.github/workflows/check-web.yml` v CI vždy selže. Příčina je zjištěná: web importuje proměnné
`PUBLIC_API_URL`, `PUBLIC_COOKIE_DOMAIN` a `PUBLIC_TURNSTILE_KEY` z `$env/static/public`, ale v CI žádný `web/.env`
neexistuje, takže `svelte-check` hlásí 6 chyb typu `Module '"$env/static/public"' has no exported member 'PUBLIC_API_URL'`.
Soubor `web/.env.example` s dummy hodnotami už v repu je – stačí ho v CI zkopírovat.

Zároveň CI nespouští `pnpm lint`. Lint má na baseline jednu chybu (`svelte/no-navigation-without-resolve`)
v `web/src/lib/components/ui/button/button.svelte`. To je komponenta generovaná nástrojem shadcn-svelte, kterou
ručně neupravujeme. Pravidlo pro generované komponenty vypneme v konfiguraci ESLintu.

Soubory k přečtení: `.github/workflows/check-web.yml`, `web/eslint.config.js`, `web/.env.example`, `web/package.json` (skripty), sekce „Známé chyby na baseline“ v `CLAUDE.md`.

## Cíl
CI pro web projde a kontroluje kromě `check` i `lint`. Lokálně `pnpm -C web lint` skončí bez chyb.

## Rozsah
- `.github/workflows/check-web.yml`
- `web/eslint.config.js`
- `CLAUDE.md` – jen sekce „Známé chyby na baseline“

## Mimo rozsah
- Neměň verze ani názvy akcí v workflow (`actions/checkout@v7`, `pnpm/setup@v3` jsou platné), ani jejich vstupy.
- Neměň `web/src/lib/components/ui/**` ani žádný jiný zdrojový soubor webu.
- Neměň `web/.env.example`.
- Nesahej na `.github/workflows/compile-server.yml` (řeší se samostatně).
- Nepřidávej závislosti.

## Postup / návrh řešení
1. V `check-web.yml` přidej před krok „Check web“ krok, který zkopíruje `web/.env.example` do `web/.env`
   (např. `name: Create dummy env`, `run: cp web/.env.example web/.env`).
2. Za krok „Check web“ přidej krok `name: Lint web`, `run: pnpm -C web lint`.
3. Do `web/eslint.config.js` přidej na konec pole konfigurací nový objekt, který pro
   `files: ['src/lib/components/ui/**']` vypne pravidlo `svelte/no-navigation-without-resolve` (`'off'`).
   Přidej nad něj jednořádkový komentář, že jde o generované shadcn-svelte komponenty.
4. Z `CLAUDE.md` odstraň odrážku o chybě lintu v `button.svelte`. Pokud v sekci nic nezůstane, napiš do ní `- Žádné.`
5. Zkontroluj, že workflow je validní YAML (např. `python3 -c "import yaml,sys; yaml.safe_load(open(sys.argv[1]))" .github/workflows/check-web.yml`;
   když `yaml` modul chybí, stačí pečlivá kontrola odsazení).

## Akceptační kritéria
- [ ] `check-web.yml` vytváří `web/.env` z `web/.env.example` před `pnpm -C web check`.
- [ ] `check-web.yml` spouští `pnpm -C web lint` po `check`.
- [ ] `pnpm -C web lint` lokálně projde bez chyb.
- [ ] Pravidlo je vypnuté jen pro `src/lib/components/ui/**`, ne globálně.
- [ ] `CLAUDE.md` už neuvádí chybu lintu jako známou.
- [ ] Žádné jiné soubory nejsou změněny.

## Ověření
```bash
[ -f web/.env ] || cp web/.env.example web/.env
pnpm -C web install --frozen-lockfile
pnpm -C web check
pnpm -C web lint
pnpm -C web build
git diff --stat master...HEAD
```

## Report
**Výsledek:** blokováno (zbývá jedna otázka)
**Větev:** agent/001-ci-web

### Co jsem udělal
- `.github/workflows/check-web.yml`: krok `Create dummy env` (kopie `.env.example`) před `check`, krok `Lint web` po `check`.
- `web/eslint.config.js`: pravidlo `svelte/no-navigation-without-resolve` vypnuté jen pro `src/lib/components/ui/**`.
- `CLAUDE.md`: sekce „Známé chyby na baseline“ nyní `- Žádné.`

### Ověření
- `pnpm -C web check` → 0 chyb, 4 warningy v CSS (baseline stejný).
- `pnpm -C web exec eslint .` → OK, 0 chyb (baseline: 1 chyba v button.svelte).
- `pnpm -C web lint` → **selže** už v `prettier --check .` na `web/CLAUDE.md` (stejně na baseline bez mých změn). Do eslintu se tak skript `&&` ani nedostane.
- `pnpm -C web build` a YAML validace (chybí modul `yaml`, odsazení zkontrolováno ručně) → nespuštěno/ručně; `reviewer` nespuštěn kvůli blokaci.

### Rozhodnutí
- Žádné.

### Neověřeno
- Běh workflow v GitHub Actions.

### Otázky / poznámky
- `web/CLAUDE.md` není naformátovaný prettierem (tabulky, prázdné řádky), proto `pnpm lint` i CI lint selže. Soubor je mimo rozsah issue. Varianty: (a) povolit mi spustit `prettier --write web/CLAUDE.md`, (b) přidat `CLAUDE.md` do `web/.prettierignore`. Doporučuji (a).
- Po vyřešení zbývá jen spustit lint + build a nechat projít `reviewer`.
