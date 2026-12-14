# Bacache – instrukce pro agenta

Bacache je malé prohlížedlo školních rozvrhů pro uzavřenou skupinu uživatelů (whitelist přes pozvánky, přihlášení Googlem).
Server pravidelně stahuje rozvrhy tříd a učitelů z API systému **Bakaláři** (`/api/3/timetable/...`), ukládá je do Postgresu
a servíruje je webu. Smysl: vidět rozvrh libovolné třídy / učitele (později i učeben), protože veřejné rozvrhy v UI Bakalářů nefungují.

Podrobnosti k jednotlivým částem jsou v `server/CLAUDE.md` a `web/CLAUDE.md`.

## Struktura repa

| Cesta | Obsah |
|---|---|
| `server/` | Backend: Kotlin, Ktor, Exposed, Flyway, Koin. Gradle modul `:server`. |
| `server/src/migrator/` | Samostatný source set s generátorem SQL migrací (spouští jen člověk). |
| `web/` | Frontend: SvelteKit (SPA, adapter-static), Svelte 5, Tailwind 4, shadcn-svelte. pnpm. |
| `buildSrc/` | Parser `.env` pro Gradle tasky `run` a `generateMigration`. |
| `db/` | `compose.yml` pro lokální vývojový Postgres (spouští jen člověk). |
| `bruno/` | Kolekce HTTP requestů pro ruční testování (Bruno). Needituj. |
| `.github/workflows/` | CI pro server a web. |
| `issues/` | Zadání pro tebe. Workflow viz `issues/README.md`. |

## Stav projektu

- **Větve:** `master` je stabilní verze pro jednu školu. `multischool` je rozpracovaný refaktor na podporu více škol
  a obsahuje nedodělané části. Co přesně v ní chybí, popisují issues. Na které větvi pracuješ, určuje issue.
  Větve nemerguj ani nerebasuj, to dělá člověk.
- **Nedokončené funkce:** změny v rozvrhu (`change_type`, `change_description`) a témata hodin. Dodělávej je, jen když to issue chce.
- **Testy neexistují.** Testovací framework zaveď, jen když to issue povolí.
- `***REMOVED***` v souborech v `bruno/` je pozůstatek přepisu git historie (odstraněné tokeny). Nech to být.
  (Hodnota `REMOVED` v enumu `ChangeType` a v migraci `V4` je legitimní typ změny rozvrhu.)
- `!!bakaclassscan.py` nespouštěj. Je to ruční skript autora, který brute-forcem zkouší ID tříd proti skutečnému serveru školy.

## Ověření

Aplikaci tu nelze spustit (chybí databáze, `.env` a přístupy k Bakalářům i Google OAuth), ověření je statické:

```bash
# Backend – kompilace main i migratoru (první běh stahuje Gradle a závislosti, trvá několik minut)
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain

# Web – jednou na začátku
pnpm -C web install --frozen-lockfile
[ -f web/.env ] || cp web/.env.example web/.env    # jen dummy hodnoty, nutné pro svelte-check

# Web
pnpm -C web check     # svelte-check + TypeScript
pnpm -C web lint      # prettier --check + eslint
pnpm -C web build     # produkční build (adapter-static)
```

Spouštěj je jednou, až máš změny hotové, a jen pro části, kterých se změna týká. Čti celý výstup: některé chyby
a varování se objeví i při nulovém exit code. Známé chyby, které na base větvi selhávají už bez tvých změn, uvádí issue
v sekci „Ověření“. Když selže něco, co tam není a co se netýká tvých změn, ověř na base větvi, jestli to selhávalo už předtím.
Pokud ano, zapiš to do reportu a neopravuj to, pokud to není součástí issue.

## Hranice

- Nespouštěj `./gradlew run`, `./gradlew :server:generateMigration`, `pnpm dev`, `db/pg.sh` ani nic s `podman`/`docker`.
  Potřebují databázi nebo přístupy, které tu nejsou.
- Nekontaktuj žádný skutečný server (Bakaláři, Google, Cloudflare, produkce). Síť používej jen pro Maven/npm registry.
- Nevytvářej ani needituj `.env`, `server/dev/config/schools.conf` ani nic s tokeny či hesly. Výjimka: `web/.env` zkopírovaný z `web/.env.example`.
- Existující migrace `V*__*.sql` neměň, protože už běží v produkci. Novou migraci piš, jen když to issue žádá (viz `server/CLAUDE.md`).
  Změnu existující migrace a commit `VX__generated.sql` zablokuje pre-commit hook.
- Závislosti (`libs.versions.toml`, `package.json`, lockfile) přidávej, odebírej nebo aktualizuj, jen když to issue povolí.
- CI, `renovate.json5`, `Dockerfile` a build skripty měň, jen když jsou předmětem issue.
- Měň jen to, co issue potřebuje. Žádné refaktory, přejmenování ani přeformátování nesouvisejících souborů.
  Když narazíš na problém mimo rozsah, zapiš ho do reportu.

## Obecná pravidla pro kód

- Drž se stylu okolního kódu. Než napíšeš novou routu / službu / tabulku, najdi existující podobnou a postupuj stejně.
- Knihovny jsou ve velmi nových verzích (Kotlin 2.4, Ktor 3.5, Exposed 1.x, Svelte 5, Tailwind 4, TypeScript 6, ESLint 10)
  a tvoje znalosti jejich API můžou být zastaralé. Když si nejsi jistý, najdi použití v repu (`rg`) nebo se podívej
  do zdrojáků v Gradle cache (`~/.gradle/caches/`) či `web/node_modules/`.
- **API kontrakt:** DTO serveru (`server/.../model/answer/`) a typy webu (`web/src/types/`) se udržují ručně a musí odpovídat.
  JSON je ve `snake_case`. Když změníš jedno, změň i druhé.
- Texty v UI jsou česky. Identifikátory a komentáře v kódu anglicky.

## Git

- Pracuj na větvi `agent/<id>-<slug>` vytvořené z větve, kterou určuje issue (např. `agent/003-podman-db` z `master`).
  Commit mimo `agent/*` větev hook odmítne.
- Commituj po logických krocích ve formátu Conventional Commits se scope. Hook `commit-msg` formát kontroluje:

  ```
  <type>(<scope>): <popis v angličtině, malým písmenem, bez tečky>

  <volitelné tělo: proč>

  Issue: <id>
  ```

  Type: `feat`, `fix`, `refactor`, `perf`, `style`, `docs`, `chore`, `revert`.

  | Scope | Kdy |
  |---|---|
  | `server` | cokoli v `server/` kromě build skriptů (kód, migrace, `application.conf`) |
  | `web` | cokoli ve `web/` (kód, ESLint, Prettier, Vite, `package.json`) |
  | `build` | Gradle: `*.gradle.kts`, `gradle/`, `buildSrc/`, wrapper; `server/Dockerfile`; `db/` |
  | `workflow` | CI/CD a automatizace: `.github/`, `renovate.json5` |
  | `agent` | instrukce pro agenta: `CLAUDE.md`, `.claude/`, `issues/` |

  Příklady: `feat(server): add room timetable endpoint`, `fix(web): show error toast on failed login`,
  `docs(agent): add report to issue 001`. Změna ve více scope se rozdělí do více commitů.
- Aktualizovaný soubor issue (status + report) commituj zvlášť jako `docs(agent): ...`.
- Nepřepisuj historii (`rebase`, `reset --hard`, `push --force`, `commit --amend` na cizí commity) a nepushuj. Repo spravuje člověk.

## Práce na issue a subagenti

Postup, stavy a formát reportu jsou v `issues/README.md`.

Issue zpracováváš sám od přečtení po report. Model hlavní session volí člověk podle `model_hint` v issue.
Subagenti v `.claude/agents/`:

| Subagent | Model | Kdy |
|---|---|---|
| `mechanic` | Haiku | Volitelně: velká mechanická dávka (stejná úprava v mnoha souborech, přejmenování, boilerplate podle vzoru), kterou jde zadat přesně v pár řádcích. |
| `reviewer` | Sonnet | Vždy jednou na konci: nezávislá kontrola diffu proti issue. Nic needituje. |

- Všechno ostatní dělej přímo. Subagent začíná bez tvého kontextu a znovu čte stejné soubory, takže se delegace
  vyplatí jen u práce, kterou by bylo pomalejší udělat než zadat.
- Subagent nevidí issue ani tuto konverzaci. Předej mu přesné soubory, vzor a co nesmí měnit. CLAUDE.md už má načtený.
- Výstup `mechanic` zkontroluj v diffu. Ověřovací příkazy spusť až jednou na konci celé práce.
- `reviewer` spouštěj jednou. Jeho blokující výhrady oprav a ověř sám. Znovu ho spusť jen tehdy, když oprava přidala
  novou logiku, a to nejvýš jednou. Co zůstane sporné, zapiš do reportu.

## Definition of Done

1. Splněna všechna akceptační kritéria z issue.
2. Prošlo „Ověření“ z issue a nepřibyla žádná chyba oproti známým chybám na base větvi.
3. Diff obsahuje jen změny v rozsahu issue a `reviewer` neměl blokující výhrady (nebo jsou opravené, případně popsané v reportu).
4. Report v issue je vyplněný, status nastaven, vše commitnuto na agentní větvi.
