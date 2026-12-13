---
id: 005
title: "Multischool: API rozdělené podle škol a kontrola přístupu"
status: todo
base_branch: multischool
model_hint: sonnet
depends_on: [004]
---

## Kontext
Po issue 003 a 004 jsou data i synchronizace rozdělené podle škol. Routy s tím zatím nepočítají:

- `GET /teachers` vrací učitele **všech** škol. `GET /classes/{uuid}`, `GET /teachers/{uuid}` a timetable endpointy
  nekontrolují, jestli má uživatel ke škole přístup (`school_access`).
- `GET /school/{schoolUuid}/classes` (jednotné číslo) nesedí s `GET /schools` a `GET /schools/{uuid}`.
- Synchronizace na vyžádání je v `ClassRouting.kt` a `TeacherRouting.kt` zakomentovaná. Od issue 004 je k dispozici
  `Syncer.syncActual(schoolId: Int, weekDate: LocalDate, classBakalariIds: List<String>)`.
- `TimetableUtil.Queries.selectDayRowsByIdBetween` vybírá dny všech škol. Tabulka `days` má teď pro každou školu
  vlastní řádky, takže by se do rozvrhu dostaly duplicitní nebo cizí dny.
- Učitelský rozvrh při výpadku Bakalářů porovnává počet **všech** tříd s počtem aktualizovaných a nejstarší
  `updated_at` bere taky přes všechny školy.
- Dva dotazy za běhu spadnou: `GET /schools` volá `.map { … }` nad výsledkem dotazu až **po** skončení
  `db.transaction` (Exposed dotaz je líný). `GET /teachers/{uuid}` dotazuje úplně mimo transakci.

Soubory k přečtení: `routing/ClassRouting.kt`, `routing/TeacherRouting.kt`, `routing/SchoolRouting.kt`,
`util/TimetableUtil.kt`, `util/RoutingUtils.kt`, `service/Syncer.kt` (jen veřejné API), `model/db/*.kt`, `model/answer/*.kt`.

## Cíl
Všechny endpointy s rozvrhovými daty fungují v rámci jedné školy a vrací data jen školám, ke kterým má uživatel přístup.
Synchronizace na vyžádání je zase zapnutá.

## Rozsah
- `server/src/main/kotlin/cz/jeme/bacache/routing/ClassRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/routing/TeacherRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/routing/SchoolRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/util/TimetableUtil.kt`
- nový soubor `server/src/main/kotlin/cz/jeme/bacache/util/SchoolAccessUtil.kt`

## Mimo rozsah
- Web (issue 007). Web teď volá `/classes` a `/teachers` a po tomhle issue přestane fungovat. To je v pořádku a očekávané.
- Registrace a pozvánky (issue 006), `UserRouting`, `GoogleAuthRouting`.
- `Syncer`, migrace, DB tabulky, DTO v `model/answer/` (tvar odpovědí se nemění).
- Logika skládání rozvrhu v `TimetableUtil.buildTimetable` (časová okna, skupiny, `cycles`) – mění se jen výběr dnů.

## Návrh řešení (závazný)

### Výsledné endpointy (všechny uvnitř `authenticate("session-jwt")`)
| Endpoint | Změna |
|---|---|
| `GET /schools` | oprava: `.map` přesunout dovnitř `db.transaction` |
| `GET /schools/{uuid}` | beze změny |
| `GET /schools/{schoolUuid}/classes` | přesun z `/school/{schoolUuid}/classes` (jen cesta, logika zůstává), přesunout do `SchoolRouting.kt` |
| `GET /schools/{schoolUuid}/teachers` | **nový**, nahrazuje `GET /teachers`; stejný tvar odpovědi (`List<BacacheTeacher>`), jen učitelé dané školy; bez přístupu 404 |
| `GET /teachers` | **odstranit** |
| `GET /classes/{uuid}` | + kontrola přístupu |
| `GET /classes/{uuid}/timetable/actual/{date}` | + kontrola přístupu, dny jen školy třídy, zapnout sync na vyžádání |
| `GET /teachers/{uuid}` | dotaz do `db.transaction` + kontrola přístupu |
| `GET /teachers/{uuid}/timetable/actual/{date}` | + kontrola přístupu, vše omezit na školu učitele, zapnout sync na vyžádání |

### Kontrola přístupu (`util/SchoolAccessUtil.kt`)
```kotlin
context(_: JdbcTransaction)
fun hasSchoolAccess(userUuid: Uuid, schoolId: EntityID<Int>): Boolean
```
Funkce vrací `true`, pokud existuje řádek v `SchoolAccessTable` pro danou školu a uživatele s daným `UsersTable.uuid`.
Použij join na `UsersTable` a dotaz s `limit(1)`, ne `count()`.

Když uživatel ke škole entity přístup nemá, odpověz **stejně, jako by entita neexistovala**
(`apiException(HttpStatusCode.NotFound, FieldErrorCause("Class not found"))` apod.), ať nejde zjistit, že existuje.
Vzor kontextového parametru `context(_: JdbcTransaction)` najdeš v `TimetableUtil.Queries`.

### TimetableUtil
- `Queries.selectClassByUuid` a `Queries.selectTeacherByUuid` vybírají navíc `schoolId`.
- `Queries.selectDayRowsByIdBetween(schoolId: EntityID<Int>, dayFrom, dayTo)` filtruje i podle `DaysTable.schoolId`.
- `buildTimetable(db, schoolId: EntityID<Int>, dayFrom, dayTo, timetableRowsWhere)` předává `schoolId` do výběru dnů.

### Rozvrh třídy
- Najdi třídu (včetně `schoolId` a `bakalariId`) a ověř přístup. Pak běží stávající logika `updatedAt` / `update=true` / TTL.
- Místo zakomentovaného kódu volej `syncer.syncActual(schoolId = classRow[ClassesTable.schoolId].value, weekDate = monday, classBakalariIds = listOf(classBakalariId))`.
  `syncer` získej přes `get<Syncer>()` na začátku `classRoutes()`. Ošetření `BakalariServerException` a `bakalariOnline` zůstává.

### Rozvrh učitele
- Nejdřív najdi učitele (včetně `schoolId`), ověř přístup a teprve potom řeš synchronizaci. Teď se to děje v opačném pořadí.
- Třídy k aktualizaci: jen třídy školy učitele. Podmínka musí mít tvar
  `(ClassesTable.schoolId eq schoolId) and (ActualUpdatesTable.classId.isNull() or (<update> and (ActualUpdatesTable.updatedAt lessEq cutoff)))`,
  tj. **žádné** `orWhere` na konec dotazu, jinak by se podmínka na školu obešla.
- Sync: `syncer.syncActual(schoolId, monday, classBakaIdsToUpdate)`.
- Fallback při výpadku Bakalářů (`enoughCachedData`): počítej jen třídy dané školy a jejich `actual_updates` pro daný týden.
- `dataTimestamp` (nejstarší `updated_at`): taky jen přes třídy dané školy (join `ActualUpdatesTable` → `ClassesTable`, filtr `schoolId`).
  Když žádný záznam není, nevyhazuj `error(...)`, ale `apiException(HttpStatusCode.BadGateway, "No timetable data available")`.

## Akceptační kritéria
- [ ] Endpointy odpovídají tabulce výše; `GET /teachers` a `GET /school/...` už neexistují.
- [ ] Každý endpoint, který vrací třídu, učitele nebo rozvrh, ověřuje přístup přes `hasSchoolAccess`; bez přístupu vrací 404 jako u neexistující entity.
- [ ] Žádný Exposed dotaz v routách neběží mimo `db.transaction` (včetně iterace výsledků).
- [ ] Rozvrhy berou jen dny a třídy školy dané entity; podmínka na školu v učitelském rozvrhu se nedá obejít přes `orWhere`.
- [ ] Sync na vyžádání je zapnutý v obou rozvrhových endpointech; žádný zakomentovaný kód synchronizace nezůstal.
- [ ] Tvar JSON odpovědí se nezměnil (DTO beze změny).
- [ ] Kompilace projde; diff je jen v souborech z „Rozsahu“.

## Ověření
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
git diff --stat multischool...HEAD
rg -n '//\s*syncer' server/src/main/kotlin/cz/jeme/bacache/routing/   # musí být prázdné
rg -n 'get\("/' server/src/main/kotlin/cz/jeme/bacache/routing/        # seznam endpointů do reportu
```

## Report
<!-- vyplní agent podle issues/README.md -->
