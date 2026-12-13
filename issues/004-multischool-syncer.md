---
id: 004
title: "Multischool: synchronizace s Bakaláři pro každou školu"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: [003]
---

## Kontext
Po issue 003 mají všechny entity rozvrhu sloupec `school_id` a unikátnost `(school_id, bakalari_id)`
(u dnů `(school_id, date)`). `service/Syncer.kt` s tím ale zatím nepočítá:

- `Syncer.BakalariClient.syncActual(weekDate)` a `syncPermanent()` bez seznamu tříd jsou **prázdné stuby**.
  Plánované synchronizace v `Application.module()` je volají, takže se nic nesynchronizuje.
- ID tříd ze `schools.conf` (`BakalariConfig.classIds`) se nikam nepředávají. `ConfigService.loadSchools()` volá jen
  `syncer.createClient(url, firstRefreshToken)`.
- Inserty a upserty nenastavují `schoolId` a upserty mají konfliktní klíč jen `bakalariId` / `date`. Za běhu by tedy
  spadly na `NOT NULL` nebo na chybějící unikátní index pro `ON CONFLICT`. Seznam míst je v reportu issue 003:
  `Syncer.kt` řádky zhruba 167, 179, 231, 251, 271, 290, 311, 388.
- **Souběh:** `IdCachingRegistry` (`model/bakalari/IdCachingSerializer.kt`) je globální, není thread-safe a během
  synchronizace se maže přes `flushAll()`. Navíc každý login rotuje refresh token. Dvě synchronizace najednou
  (dvě školy, plánovaná + vyvolaná requestem) by se tedy navzájem rozbily.
- `SchedulerService.runTaskTimer` nemá ošetřené výjimky. Jediná výjimka v synchronizaci ukončí smyčku a plánovaný
  sync už nikdy znovu neproběhne.

Soubory k přečtení: `service/Syncer.kt`, `service/ConfigService.kt`, `service/SchedulerService.kt`, `Application.kt`,
`model/config/*.kt`, `model/db/*.kt`, `util/DatabaseUtils.kt`, `model/bakalari/IdCachingSerializer.kt`.
Pro srovnání, jak to fungovalo pro jednu školu: `git show master:server/src/main/kotlin/cz/jeme/bacache/service/sync/SyncerService.kt`.

## Cíl
Plánovaná synchronizace stálého i aktuálního rozvrhu funguje pro všechny školy ze `schools.conf`. Data se zapisují se
správným `school_id`, synchronizace nikdy neběží souběžně a chyba jedné školy nezastaví ostatní ani další běhy.

## Rozsah
- `server/src/main/kotlin/cz/jeme/bacache/service/Syncer.kt`
- `server/src/main/kotlin/cz/jeme/bacache/service/ConfigService.kt`
- `server/src/main/kotlin/cz/jeme/bacache/service/SchedulerService.kt`
- `server/src/main/kotlin/cz/jeme/bacache/Application.kt` (jen pokud je to nutné kvůli změně signatur)

## Mimo rozsah
- Routy (`routing/`) a zakomentovaná volání synchronizace v nich – to je issue 005. Volání v routách nech zakomentovaná.
- `InviteService` (issue 006), web, migrace, DB tabulky.
- Změny v logice zpracování rozvrhu (jak se z `BakalariTimetable` skládají lekce, skupiny, cykly) – jen doplň `schoolId` a klíče.
- `IdCachingRegistry` nepřepisuj, souběh vyřeš zámkem (viz níže).
- Žádné nové závislosti (`kotlinx.coroutines` je dostupné přes Ktor).

## Návrh řešení (závazný)

### Syncer
1. Klient patří škole. `BakalariClient` dostane `schoolId: Int` (interní `SchoolsTable.id`) a `classIds: List<String>`.
   `Syncer` drží klienty v `Map<Int, BakalariClient>` podle `schoolId`.
   `createClient(schoolId, bakalariUrl, firstRefreshToken, classIds)` při opakovaném volání pro stejnou školu klienta nahradí.
2. Jeden `kotlinx.coroutines.sync.Mutex` pro celý `Syncer`. **Každá** synchronizace jednoho klienta (login + stažení + zápis)
   běží uvnitř `mutex.withLock { … }`. Školy se tedy synchronizují postupně. Je to záměrně jednoduché řešení:
   aplikace je malá a globální `IdCachingRegistry` jinak bezpečně sdílet nejde.
3. Veřejné API `Syncer`:
   ```kotlin
   // plánované – všechny školy, každá se svými classIds; chyby jedné školy zaloguje a pokračuje další, nevyhazuje
   suspend fun syncPermanentAll()
   suspend fun syncActualAll(weekDate: LocalDate = today())

   // pro routy (issue 005) – jedna škola, vybrané třídy; výjimky (BakalariServerException) propaguje volajícímu
   suspend fun syncActual(schoolId: Int, weekDate: LocalDate, classBakalariIds: List<String>)
   ```
   Pro neznámé `schoolId` vyhoď `IllegalArgumentException`. Prázdné stuby `syncActual(weekDate)` a `syncPermanent()`
   v `BakalariClient` odstraň. Implementace pro jednu třídu nebo seznam tříd už existují, jen je napoj.
4. Všude, kde klient zapisuje do tabulek se `schoolId`, nastav `it[schoolId] = this@BakalariClient.schoolId`.
   Platí to pro `TeachersTable`, `SubjectsTable`, `RoomsTable`, `ClassesTable`, `GroupsTable`, `DaysTable`,
   `ActualLessonsTable` a `PermanentLessonsTable`. Konfliktní klíče upsertů:
   - `upsertAndGetId(XTable.schoolId, XTable.bakalariId, …)` pro teachers, subjects, rooms, classes, groups
   - `DaysTable.upsertAndGetId(DaysTable.schoolId, DaysTable.date)`
5. Mazání starých lekcí před zápisem nového rozvrhu musí mazat jen lekce dané třídy. Třída je už vázaná na školu,
   takže stačí zkontrolovat, že podmínka obsahuje `classId`, a případně doplnit i `schoolId`.
6. Na začátku synchronizace každého klienta (uvnitř zámku) zůstává `IdCachingRegistry.flushAll()`.

### ConfigService
7. `loadSchools()` potřebuje interní ID školy. Místo `SchoolsTable.upsert` použij `SchoolsTable.upsertAndGetId(SchoolsTable.bakalariClientId, onUpdateExclude = listOf(SchoolsTable.uuid))`
   a pak zavolej `syncer.createClient(schoolId, url, firstRefreshToken, classIds)`. Opravdu předej `classIds` z configu.
   URL převáděj přes existující `parseBakalariUrl` jednotně, ať insert, select i klient používají stejný řetězec.
   Teď select porovnává surovou hodnotu `school.bakalari.url` – sjednoť ho na `parseBakalariUrl(...).toString()`.

### SchedulerService
8. V `runTaskTimer` obal volání `block()` v `try/catch`. `CancellationException` znovu vyhoď, ostatní výjimky zaloguj
   (`logger.error("Scheduled task failed", e)`) a smyčka pokračuje dál. Totéž udělej v `runTask`.

### Application
9. Plánované úlohy volají `syncer.syncPermanentAll()` a `syncer.syncActualAll()`.

## Akceptační kritéria
- [ ] Žádný prázdný stub synchronizace v `Syncer` nezůstal; plánované úlohy volají `…All()` metody, které synchronizují třídy ze `schools.conf` pro každou školu.
- [ ] Každý insert/upsert do tabulek se `schoolId` ho nastavuje; konfliktní klíče upsertů odpovídají unikátním indexům z issue 003.
- [ ] Každá synchronizace klienta běží pod jedním sdíleným `Mutex`.
- [ ] Chyba synchronizace jedné školy zastaví jen tu školu; `…All()` metody nevyhazují; `SchedulerService` přežije výjimku v úloze.
- [ ] `syncActual(schoolId, weekDate, classBakalariIds)` existuje a propaguje `BakalariServerException`.
- [ ] `ConfigService` předává `schoolId` a `classIds` a používá jednotně normalizovanou URL.
- [ ] Kompilace projde; diff je jen v souborech z „Rozsahu“.

## Ověření
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
git diff --stat multischool...HEAD
rg -n 'insert|upsert' server/src/main/kotlin/cz/jeme/bacache/service/Syncer.kt   # ruční kontrola schoolId u každého výskytu
```

V reportu v sekci „Neověřeno“ uveď, co je potřeba otestovat za běhu: synchronizace dvou škol, převod staré školy,
rotace refresh tokenu.

## Report

**Výsledek:** hotovo
**Větev:** agent/004-multischool-syncer (commity: 28a6fd4)

### Co jsem udělal
- `Syncer.kt`: klienti v mapě podle `schoolId`, `classIds` v klientovi, jeden sdílený `Mutex`, `syncPermanentAll()`, `syncActualAll()`, `syncActual(schoolId, weekDate, classBakalariIds)`; prázdné stuby odstraněny; `schoolId` doplněn do všech insertů/upsertů a konfliktní klíče upsertů.
- `ConfigService.kt`: `upsertAndGetId` pro školu, předání `schoolId` a `classIds`, jednotná normalizovaná URL.
- `SchedulerService.kt`: `runSafely` s `try/catch` (`CancellationException` se vyhazuje znovu) v `runTask` i `runTaskTimer`.
- `Application.kt`: plánované úlohy volají `…All()`.

### Ověření
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin` → OK (baseline OK).
- `rg 'insert|upsert' Syncer.kt` → `schoolId` je u všech tabulek, které ho mají.
- `reviewer`: žádné blokující výhrady.

### Rozhodnutí
- Mazání lekcí zůstalo podle `classId` (třída je vázaná na školu).
- `…All()` zachytává `Exception`, ne `Error`.

### Neověřeno
- Synchronizace dvou škol za běhu, převod staré školy, rotace refresh tokenu, chování mutexu při souběhu plánované a vyvolané synchronizace.

### Otázky / poznámky
- Žádné.

