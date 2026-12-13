---
id: 003
title: "Multischool: Exposed tabulky podle nové migrace V11"
status: todo
base_branch: multischool
model_hint: sonnet
depends_on: []
---

## Kontext
Větev `multischool` přepisuje aplikaci na podporu více škol (více Bakaláři serverů najednou). Poslední migrace `V11__more_schools.sql` přidává `school_id` do všech entit rozvrhu,
mění unikátnost `bakalari_id` na „unikátní v rámci školy“ a přidává `school_id` do pozvánek.

Exposed definice v `server/src/main/kotlin/cz/jeme/bacache/model/db/` za schématem zaostávají: `schoolId` mají jen
`ClassesTable` a `ActualLessonsTable`, a i ty mají špatnou unikátnost. Ostatní tabulky `schoolId` nemají vůbec,
takže insert by za běhu spadl na `NOT NULL`. `BakalariClassIdsTable` je pozůstatek: tabulka v DB neexistuje
a ID tříd se teď berou ze `schools.conf`.

**Migrace je hotová a zdrojem pravdy. Nesahej na ni** – Kotlin musí odpovídat jí, ne naopak.

Soubory k přečtení:
- `server/src/main/resources/db/migration/V11__more_schools.sql` (hlavně) a pro původní tvar tabulek `V2`–`V9`
- všechny soubory v `server/src/main/kotlin/cz/jeme/bacache/model/db/`
- `server/src/migrator/kotlin/cz/jeme/bacache/migrate/MigrationGenerator.kt`

## Cíl
Exposed definice tabulek přesně odpovídají schématu po migraci `V11__multischool.sql`.

## Rozsah
- `server/src/main/kotlin/cz/jeme/bacache/model/db/*.kt` (úpravy tabulek uvedených níže, smazání `BakalariClassIdsTable.kt`)
- `server/src/migrator/kotlin/cz/jeme/bacache/migrate/MigrationGenerator.kt` (jen seznam `TABLES`)

## Mimo rozsah
- Žádné změny v `server/src/main/resources/db/migration/` (ani nová migrace).
- Neměň `Syncer`, routy, služby ani web. Kód, který tabulky používá, se upraví v dalších issues.
  Pokud se kvůli změnám něco **nezkompiluje**, oprav jen to minimum nutné pro kompilaci a zapiš to do reportu.
  Insert, který se zkompiluje, ale za běhu by selhal (chybějící `school_id`), neopravuj, jen ho vypiš do reportu.
- Nevytvářej Kotlin tabulku pro `week_cycles` (kód ji nepoužívá).

## Postup / návrh řešení

Vzor reference na školu (stejný, jaký už je v `ClassesTable`):
```kotlin
val schoolId = reference(
    "school_id", SchoolsTable,
    onDelete = ReferenceOption.RESTRICT,
    onUpdate = ReferenceOption.CASCADE
)
```
Vzor složeného unikátního indexu (stejný jako v `SchoolAccessTable`, název musí odpovídat názvu constraintu v SQL):
```kotlin
init {
    uniqueIndex("uidx_teachers_school_bakalari", schoolId, bakalariId)
}
```

| Tabulka | Změna |
|---|---|
| `TeachersTable`, `SubjectsTable`, `RoomsTable`, `GroupsTable` | přidat `schoolId` jako první sloupec; u `bakalariId` odebrat `.uniqueIndex()`; přidat `init { uniqueIndex("uidx_<tabulka>_school_bakalari", schoolId, bakalariId) }` – názvy přesně podle SQL |
| `ClassesTable` | `schoolId` už má; u `bakalariId` odebrat `.uniqueIndex()`; přidat `init { uniqueIndex("uidx_classes_school_bakalari", schoolId, bakalariId) }` |
| `DaysTable` | přidat `schoolId` jako první sloupec; u `date` odebrat `.uniqueIndex()`; přidat `init { uniqueIndex("uidx_days_school_date", schoolId, date) }` |
| `PermanentLessonsTable` | přidat `schoolId` hned za `hourNumber` (stejně jako v `ActualLessonsTable`) |
| `ActualLessonsTable` | beze změny |
| `InvitationsTable` | přidat `schoolId` za `email` |
| `BakalariClientsTable` | u `url` doplnit `.uniqueIndex()` (v SQL je `UNIQUE`, `ConfigService` na tom staví `insertIgnore`) |
| `SchoolsTable`, `SchoolAccessTable` | zkontrolovat proti SQL, měnit jen při nesouladu |
| `BakalariClassIdsTable` | smazat soubor |

`uuid` sloupce zůstávají globálně unikátní (`.uniqueIndex()` nech).

V `MigrationGenerator.kt` odeber `BakalariClassIdsTable` ze seznamu `TABLES`. Nic jiného tam neměň.

Nakonec projdi celý `server/src/main/kotlin` a najdi všechna místa, kde se vkládá nebo upsertuje do tabulek s `schoolId`
(`insert`, `insertAndGetId`, `insertIgnore…`, `upsert`, `upsertAndGetId`, `batchInsert`, …) a `schoolId` se nenastavuje.
Vypiš je do reportu (soubor:řádek, tabulka). Neopravuj je – jsou podkladem pro další issue.

## Akceptační kritéria
- [ ] Každá tabulka z výčtu odpovídá `V11__multischool.sql` (sloupec `school_id`, reference, složené unikátní indexy se stejnými názvy jako v SQL).
- [ ] `BakalariClassIdsTable` je smazaná a není v `TABLES`.
- [ ] V `server/src/main/resources/db/migration/` není žádná změna.
- [ ] Kompilace projde.
- [ ] Report obsahuje seznam insertů/upsertů bez `schoolId`.

## Ověření
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
git diff --stat multischool...HEAD
git diff --stat multischool...HEAD -- server/src/main/resources/   # musí být prázdné
```

## Report
<!-- vyplní agent podle issues/README.md -->
