---
id: 002
title: Opravit kompilaci serveru na master
status: review
base_branch: master
model_hint: haiku
depends_on: [001]
---

## Kontext
Workflow „Compile server“ v CI padá na `master` s chybami:

```
e: .../server/src/main/kotlin/cz/jeme/bacache/Modules.kt:31:13 No parameter with name 'placeholders' found.
e: .../server/src/main/kotlin/cz/jeme/bacache/Modules.kt:31:45 Unresolved reference 'Placeholders'.
```

Příčina: do `master` se omylem dostal kus kódu z rozpracované větve `multischool`. `Modules.kt` předává do konstruktoru
`DatabaseRegistry` parametr `placeholders = DatabaseRegistry.Placeholders(legacySchoolName = ...)`, ale `DatabaseRegistry`
na `master` žádný takový parametr ani třídu `Placeholders` nemá. Na `master` nic jiného placeholdery nepoužívá:
migrace neobsahují `${...}` a `application.conf` nemá klíč `db.legacySchoolName`.

Soubory k přečtení: `server/src/main/kotlin/cz/jeme/bacache/Modules.kt`, `server/src/main/kotlin/cz/jeme/bacache/DatabaseRegistry.kt`.

## Cíl
`master` se zase zkompiluje. Oprava je odstranění osiřelého argumentu `placeholders` z `Modules.kt`.

## Rozsah
- `server/src/main/kotlin/cz/jeme/bacache/Modules.kt`

## Mimo rozsah
- Nepřidávej `Placeholders` do `DatabaseRegistry` ani nic neportuj z `multischool`.
- Neměň `application.conf`, migrace ani CI.
- Na větvi `multischool` nic neměň (viz krok 4 – jen čtení).

## Postup / návrh řešení
1. Spusť ověření na baseline. Očekávaná chyba je ta z „Kontextu“. Kompilace se v sandboxu spouští poprvé, takže
   stažení Gradle a závislostí může trvat několik minut. Pokud selže stahování (síť), zastav se a nastav `blocked`.
2. V `Modules.kt` v `databaseModule` odstraň argument `placeholders = DatabaseRegistry.Placeholders(...)` včetně
   čárky za předchozím argumentem `password`. Nic jiného neměň.
3. Spusť ověření znovu.
4. Jen pro informaci (nic necommituj): zjisti, jestli se zkompiluje větev `multischool`. Použij samostatný worktree,
   ať nepřepínáš svou větev:
   ```bash
   git worktree add /tmp/bacache-multischool multischool
   (cd /tmp/bacache-multischool && ./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain)
   git worktree remove --force /tmp/bacache-multischool
   ```
   Výsledek (prošlo / seznam chyb `e:` s cestami a řádky) zapiš do reportu do „Otázky / poznámky“.

## Akceptační kritéria
- [ ] `./gradlew :server:compileKotlin :server:compileMigratorKotlin` na agentní větvi projde.
- [ ] Diff obsahuje jen odstranění argumentu `placeholders` v `Modules.kt` (+ issue).
- [ ] Report obsahuje výsledek kompilace `multischool`.

## Ověření
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin :server:testClasses --console=plain
git diff --stat master...HEAD
```

## Report
**Výsledek:** hotovo
**Větev:** agent/002-fix-master-compile (commity: f2debf2)

### Co jsem udělal
- `server/src/main/kotlin/cz/jeme/bacache/Modules.kt`: odstraněn argument `placeholders = DatabaseRegistry.Placeholders(...)` z `databaseModule` (včetně čárky za `password`).

### Ověření
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin` → baseline: FAILED (2 chyby `e:` z issue, Modules.kt:31:13 a 31:45); teď: BUILD SUCCESSFUL
- `./gradlew ... :server:testClasses` → BUILD SUCCESSFUL
- `git diff --stat master...HEAD` → jen `Modules.kt` (+ issue)

### Rozhodnutí
- Žádná.

### Neověřeno
- Chování za běhu (start aplikace, připojení k DB).

### Otázky / poznámky
- Větev `multischool` (informativně, v samostatném worktree, nic necommitnuto): `:server:compileKotlin :server:compileMigratorKotlin` → BUILD SUCCESSFUL, žádné chyby `e:`.
- Reviewer: OK, bez blokujících výhrad.
