---
id: 010
title: "Sync: don't require exactly one class in a timetable response"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: []
---

## Context
On-demand sync of an actual timetable fails when the user switches the week:

```
INFO  Syncer - Fetching actual timetable for class 0D
INFO  Syncer - Writing actual timetable for class 0D to database
ERROR StatusPagesKt - An exception occurred:
java.lang.IllegalArgumentException: More than one class in permanent class timetable
    at cz.jeme.bacache.service.Syncer$BakalariClient.updateEntitiesAndGetClassId(Syncer.kt:370)
    at cz.jeme.bacache.service.Syncer$BakalariClient.syncActual(Syncer.kt:179)
```

`updateEntitiesAndGetClassId` in `server/src/main/kotlin/cz/jeme/bacache/service/Syncer.kt` does
`require(timetable.classes.size == 1)` and takes `timetable.classes[0]` as the synced class. The `Classes` list of a
Bakaláři timetable response lists the classes that appear in the response. That isn't always exactly one:

- **0 classes** – a week without lessons (e.g. holidays: week 52 is the Christmas break). The days are still there
  (with their day type and description) and must be stored, otherwise the web shows nothing for the week.
- **more than 1 class** – lessons shared with other classes can bring other classes into the list.

The message "More than one class" is also misleading for the 0 case. The same code is on `master`
(`service/sync/SyncerService.kt`), so it isn't caused by the multischool refactor; it's fixed here on `multischool` only.

The class being synced is always known: both `syncActual` and `syncPermanent` iterate a map keyed by the requested
class Bakaláři ID (`classBakalariId`).

Files to read: `service/Syncer.kt`, `model/bakalari/BakalariTimetable.kt`, `model/bakalari/BakalariClass.kt`,
`model/bakalari/BakalariId.kt`, `model/db/ClassesTable.kt` (all under `server/src/main/kotlin/cz/jeme/bacache/`).

## Goal
Syncing a timetable identifies the class by the requested Bakaláři ID, so responses with 0 or several classes are
stored correctly, and a week without lessons is synced like any other week.

## Scope
- `server/src/main/kotlin/cz/jeme/bacache/service/Syncer.kt`

## Out of scope
- `master` and its `SyncerService.kt`.
- What happens to the other classes in the list (they aren't upserted, as today) and how groups are assigned to a class
  (`updateGroups(forClassId = …)` stays as it is).
- Routes, the web, the DB schema, `IdCachingRegistry`.

## Design / decisions
- `updateEntitiesAndGetClassId(classBakalariId: String, timetable: BakalariTimetable): Int?`
  1. Upserts teachers, subjects and rooms as today.
  2. Finds the synced class in `timetable.classes` by `bakalariId.string == classBakalariId`.
  3. Found → `updateClassAndGetId(it)` as today.
  4. Not found → look up the existing row in `ClassesTable` by `(schoolId, bakalariId)` of this client
     (inside `db.transaction`). The class normally exists from the permanent sync.
  5. Neither → log a warning (`"Class $classBakalariId not in the timetable response and not in the database, skipping"`)
     and return `null`.
  6. Otherwise upsert the groups for the class as today and return its ID.
- Remove the `require(timetable.classes.size == 1)`.
- `syncActual` and `syncPermanent` pass `classBakalariId` and skip the class when the result is `null`
  (no lessons written, no `actual_updates` row) and continue with the next class.
- When the response has more than one class, log at `info` level which class IDs it contained
  (helps to see how often it happens).

## Acceptance criteria
- [ ] No `require` on the number of classes remains; the synced class is chosen by the requested Bakaláři ID.
- [ ] A response with no classes stores the days (and the `actual_updates` row) for an existing class.
- [ ] A response with several classes stores the lessons under the requested class.
- [ ] An unknown class missing from the response is skipped with a warning; the other classes of the same sync continue.
- [ ] The diff touches only `Syncer.kt`.

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
```
Known failures on base branch: –

## Report

**Result:** done
**Branch:** agent/010-sync-class-lookup (commits: 08eafcd)

### What I did
- `updateEntitiesAndGetClassId(classBakalariId, timetable): Int?` in `server/src/main/kotlin/cz/jeme/bacache/service/Syncer.kt`: removed the `require`, picks the class by requested Bakaláři ID, falls back to the existing `ClassesTable` row by `(schoolId, bakalariId)`, otherwise warns and returns `null`.
- Logs the class IDs at `info` level when a response contains more than one class.
- `syncActual` and `syncPermanent` pass `classBakalariId` and skip the class on `null`.

### Verification
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain` → OK
- reviewer → no blocking findings

### Decisions
- –

### Not verified
- Runtime behaviour: sync of a week without lessons (e.g. week 52), a response with several classes, and the skip path for an unknown class.

### Questions / notes
- –

