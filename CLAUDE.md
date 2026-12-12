# Bacache – instrukce pro agenta

Bacache je malé prohlížedlo školních rozvrhů pro uzavřenou skupinu uživatelů (whitelist přes pozvánky, přihlášení Googlem).
Server pravidelně stahuje rozvrhy tříd a učitelů z API systému **Bakaláři** (`/api/3/timetable/...`), ukládá je do Postgresu
a servíruje je webu. Smysl: vidět rozvrh libovolné třídy / učitele (později i učeben), protože veřejné rozvrhy v UI Bakalářů nefungují.

Podrobnosti k jednotlivým částem jsou v `server/CLAUDE.md` a `web/CLAUDE.md` – přečti si ten, ve kterém pracuješ.

## Struktura repa

| Cesta | Obsah |
|---|---|
| `server/` | Backend: Kotlin, Ktor, Exposed, Flyway, Koin. Gradle modul `:server`. |
| `server/src/migrator/` | Samostatný source set s generátorem SQL migrací (spouští jen člověk). |
| `web/` | Frontend: SvelteKit (SPA, adapter-static), Svelte 5, Tailwind 4, shadcn-svelte. pnpm. |
| `buildSrc/` | Parser `.env` pro Gradle tasky `run` a `generateMigration`. |
| `db/` | `compose.yml` pro lokální vývojový Postgres (spouští jen člověk). |
| `bruno/` | Kolekce HTTP requestů pro ruční testování (Bruno). Needituj. |
| `.github/workflows/` | CI: kompilace serveru, `pnpm check` webu. |
| `issues/` | Zadání pro tebe. Workflow viz `issues/README.md`. |

## Stav projektu – čti pozorně

- **Větve:** `master` = stabilní verze pro jednu školu. `multischool` = rozpracovaný a **nedokončený** velký refaktor
  na podporu více škol (obsahuje prázdné stuby, např. `Syncer.BakalariClient.syncActual()` bez parametrů, zakomentovaný kód
  v `ClassRouting.kt`). Na které větvi pracuješ, vždy určuje issue. Větve nikdy sám nemerguj ani nerebasuj.
- **Nedokončené funkce:** změny v rozvrhu (`change_type`, `change_description`) a témata hodin. Nedodělávej je, pokud to issue výslovně nechce.
- **Testy neexistují.** Nezaváděj testovací framework, pokud to issue výslovně nepovolí.
- `***REMOVED***` v souborech v `bruno/` je pozůstatek přepisu git historie (odstraněné tokeny). Neřeš to a nenahrazuj.
  (Hodnota `REMOVED` v enumu `ChangeType` a v migraci `V4` je legitimní – to je typ změny rozvrhu.)
- `!!bakaclassscan.py` je ruční skript autora pro hledání ID tříd brute-forcem proti skutečnému serveru školy. **Nikdy ho nespouštěj.**

## Ověření – co v sandboxu funguje

Aplikaci nelze spustit (chybí databáze, `.env` a přístupy k Bakalářům i Google OAuth). Tvoje ověření je statické:

```bash
# Backend – kompilace main i migratoru (první běh stahuje Gradle a závislosti, trvá několik minut)
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain

# Web – jednou na začátku
pnpm -C web install --frozen-lockfile
[ -f web/.env ] || cp web/.env.example web/.env    # jen dummy hodnoty, nutné pro svelte-check

# Web – ověření
pnpm -C web check     # svelte-check + TypeScript
pnpm -C web lint      # prettier --check + eslint
pnpm -C web build     # produkční build (adapter-static)
```

Výstup příkazů čti celý, nestačí exit code. Pokud něco selže ještě **před** tvou změnou, zapiš to do reportu a neopravuj to,
pokud to není součástí issue.

### Známé chyby na baseline (existují i bez tvých změn)
- `pnpm -C web lint`: 1 chyba `svelte/no-navigation-without-resolve` v `web/src/lib/components/ui/button/button.svelte`.

## Co nikdy nedělej

- Nespouštěj `./gradlew run`, `./gradlew :server:generateMigration`, `pnpm dev`, `db/pg.sh` ani nic s `podman`/`docker` – nefungují tu a nemají fungovat.
- Nekontaktuj žádný skutečný server (Bakaláři, Google, Cloudflare, produkce). Síť máš jen na Maven/npm registry.
- Nevytvářej ani needituj `.env`, `server/dev/config/schools.conf` ani nic s tokeny či hesly. Výjimka: `web/.env` zkopírovaný z `web/.env.example`.
- **Nikdy neměň existující migrace `V*__*.sql`** – už běží v produkci. Novou migraci piš jen tehdy, když to issue výslovně žádá (viz `server/CLAUDE.md`).
- Nikdy necommituj `VX__generated.sql`.
- Nepřidávej, neodebírej ani neaktualizuj závislosti (`libs.versions.toml`, `package.json`, lockfile), pokud to issue výslovně nepovolí.
- Neměň CI, `renovate.json5`, `Dockerfile` ani build skripty, pokud to není předmětem issue.
- Needituj kód mimo rozsah issue – žádné „když už jsem tu“ refaktory, přejmenování ani přeformátování nesouvisejících souborů.

## Obecná pravidla pro kód

- Drž se stylu okolního kódu. Než napíšeš novou routu / službu / tabulku, najdi existující podobnou a postupuj stejně.
- Knihovny jsou ve **velmi nových verzích** (Kotlin 2.4, Ktor 3.5, Exposed 1.x, Svelte 5, Tailwind 4, TypeScript 6, ESLint 10).
  Tvoje znalosti API můžou být zastaralé. Když si nejsi jistý, najdi použití v repu (`rg`) nebo se podívej do zdrojáků
  v Gradle cache (`~/.gradle/caches/`) či `web/node_modules/`. Nehádej.
- **API kontrakt:** DTO serveru (`server/.../model/answer/`) a typy webu (`web/src/types/`) se udržují ručně a musí odpovídat.
  JSON je ve `snake_case`. Když změníš jedno, změň i druhé.
- Texty v UI jsou česky. Identifikátory a komentáře v kódu anglicky.

## Git

- Pracuj na větvi `agent/<id>-<slug>` vytvořené z větve, kterou určuje issue (např. `agent/003-podman-db` z `master`).
- Commituj po logických krocích. Každý commit **musí** dodržovat [Conventional Commits](https://www.conventionalcommits.org/)
  se scope (vynucuje to `commit-msg` hook):

  ```
  <type>(<scope>): <popis v angličtině, malým písmenem, bez tečky>

  <volitelné tělo: proč>

  Issue: <id>
  ```

  | Type | Kdy |
  |---|---|
  | `feat` | nová funkce nebo chování |
  | `fix` | oprava chyby |
  | `refactor` | změna struktury kódu bez změny chování |
  | `perf` | zrychlení |
  | `style` | jen formátování |
  | `docs` | dokumentace a komentáře |
  | `chore` | údržba, konfigurace, nástroje |
  | `revert` | vrácení commitu |

  | Scope | Kdy |
  |---|---|
  | `server` | cokoli v `server/` kromě build skriptů (kód, migrace, `application.conf`) |
  | `web` | cokoli ve `web/` (kód, ESLint, Prettier, Vite, `package.json`) |
  | `build` | Gradle: `*.gradle.kts`, `gradle/`, `buildSrc/`, wrapper; `server/Dockerfile`; `db/` |
  | `workflow` | CI/CD a automatizace: `.github/`, `renovate.json5` |
  | `agent` | instrukce pro agenta: `CLAUDE.md`, `.claude/`, `issues/` |

  Příklady: `feat(server): add room timetable endpoint`, `fix(web): show error toast on failed login`,
  `chore(workflow): run lint in web CI`, `chore(build): align Dockerfile JDK with toolchain`, `docs(agent): add report to issue 001`.
  Změna, která zasahuje do více scope, se rozdělí do více commitů. Řádek `Issue: <id>` patří do patičky každého commitu.
- Aktualizovaný soubor issue (status + report) commituj zvlášť jako `docs(agent): ...`.
- Nikdy necommituj přímo do `master` ani `multischool`. Nikdy nepřepisuj historii (`rebase`, `reset --hard`, `push --force`, `commit --amend` na cizí commity). Nepushuj.

## Workflow s issues a delegace

Postup práce na issue, šablona a formát reportu: **`issues/README.md`**. Řiď se jím přesně.

Jsi hlavní agent (orchestrátor) – vlastníš issue od přečtení po report. Práci můžeš delegovat subagentům
z `.claude/agents/`:

| Subagent | Model | Na co |
|---|---|---|
| `implementer` | Sonnet | Implementace s logikou: nové routy, služby, dotazy, Svelte komponenty, cokoli s typy nebo nejasností. |
| `mechanic` | Haiku | Mechanické úpravy s naprosto přesným zadáním: přejmenování, přesun, boilerplate podle vzoru, úprava textů. |
| `reviewer` | Sonnet | Na konci: nezávislá kontrola diffu proti issue (rozsah, akceptační kritéria, zakázané věci). Nic needituje. |

Pravidla delegace:
- Subagentovi předej vše potřebné: přesné soubory, vzor k napodobení, co nesmí měnit a jak ověřit. Nevidí issue ani tuto konverzaci.
- Haiku dostává jen úkoly, kde není co rozhodovat. Když váháš, použij Sonnet.
- Výstup každého subagenta ověř sám (diff + příkazy z „Ověření“), než ho přijmeš.
- Malé issue (pár řádků v jednom souboru) klidně udělej sám bez delegace.

## Definition of Done

1. Splněna všechna akceptační kritéria z issue.
2. Prošly všechny příkazy ze sekce „Ověření“ v issue (a nepřibyla žádná nová chyba oproti baseline).
3. Diff obsahuje jen změny v rozsahu issue; `reviewer` neměl blokující výhrady.
4. Report v issue je vyplněný, status nastaven, vše commitnuto na agentní větvi.
