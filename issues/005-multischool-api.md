---
id: 005
title: "Multischool: per-school API and access control"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: [004]
---

## Context
After issues 003 and 004, both the data and the synchronization are split by school. The routes don't account for it yet:

- `GET /teachers` returns the teachers of **all** schools. `GET /classes/{uuid}`, `GET /teachers/{uuid}` and the
  timetable endpoints don't check whether the user has access to the school (`school_access`).
- `GET /school/{schoolUuid}/classes` (singular) is inconsistent with `GET /schools` and `GET /schools/{uuid}`.
- On-demand synchronization is commented out in `ClassRouting.kt` and `TeacherRouting.kt`. Since issue 004,
  `Syncer.syncActual(schoolId: Int, weekDate: LocalDate, classBakalariIds: List<String>)` is available.
- `TimetableUtil.Queries.selectDayRowsByIdBetween` selects the days of all schools. The `days` table now has separate
  rows per school, so the timetable would get duplicate or foreign days.
- When Bakaláři is down, the teacher timetable compares the count of **all** classes with the count of updated ones,
  and takes the oldest `updated_at` across all schools too.
- Two queries fail at runtime: `GET /schools` calls `.map { … }` on the query result **after** `db.transaction`
  has ended (an Exposed query is lazy). `GET /teachers/{uuid}` queries entirely outside a transaction.

Files to read: `routing/ClassRouting.kt`, `routing/TeacherRouting.kt`, `routing/SchoolRouting.kt`,
`util/TimetableUtil.kt`, `util/RoutingUtils.kt`, `service/Syncer.kt` (public API only), `model/db/*.kt`, `model/answer/*.kt`
(all under `server/src/main/kotlin/cz/jeme/bacache/`).

## Goal
All endpoints with timetable data work within a single school and return data only for schools the user has access to.
On-demand synchronization is enabled again.

## Scope
- `server/src/main/kotlin/cz/jeme/bacache/routing/ClassRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/routing/TeacherRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/routing/SchoolRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/util/TimetableUtil.kt`
- new file `server/src/main/kotlin/cz/jeme/bacache/util/SchoolAccessUtil.kt`

## Out of scope
- The web (issue 007). It calls `/classes` and `/teachers` and will stop working after this issue. That is expected.
- Registration and invitations (issue 006), `UserRouting`, `GoogleAuthRouting`.
- `Syncer`, migrations, DB tables, DTOs in `model/answer/` (the response shape doesn't change).
- The timetable assembly logic in `TimetableUtil.buildTimetable` (time windows, groups, `cycles`). Only the day selection changes.

## Design / decisions

### Resulting endpoints (all inside `authenticate("session-jwt")`)
| Endpoint | Change |
|---|---|
| `GET /schools` | fix: move `.map` inside `db.transaction` |
| `GET /schools/{uuid}` | unchanged |
| `GET /schools/{schoolUuid}/classes` | moved from `/school/{schoolUuid}/classes` (path only, logic unchanged), moved into `SchoolRouting.kt` |
| `GET /schools/{schoolUuid}/teachers` | **new**, replaces `GET /teachers`; same response shape (`List<BacacheTeacher>`), only the school's teachers; 404 without access |
| `GET /teachers` | **remove** |
| `GET /classes/{uuid}` | + access check |
| `GET /classes/{uuid}/timetable/actual/{date}` | + access check, only the class's school's days, enable on-demand sync |
| `GET /teachers/{uuid}` | query inside `db.transaction` + access check |
| `GET /teachers/{uuid}/timetable/actual/{date}` | + access check, restrict everything to the teacher's school, enable on-demand sync |

Reason for `/schools/{schoolUuid}/…`: one consistent prefix for everything that belongs to a school; the web (issue 007)
will have the school in the URL.

### Access check (`util/SchoolAccessUtil.kt`)
```kotlin
context(_: JdbcTransaction)
fun hasSchoolAccess(userUuid: Uuid, schoolId: EntityID<Int>): Boolean
```
Returns `true` if `SchoolAccessTable` has a row for the school and the user with the given `UsersTable.uuid`.
Join `UsersTable` and use `limit(1)`, not `count()`. The context-parameter pattern is in `TimetableUtil.Queries`.

Without access, respond **exactly as if the entity didn't exist** (e.g. `apiException(HttpStatusCode.NotFound, FieldErrorCause("Class not found"))`),
so its existence can't be probed.

### TimetableUtil
- `Queries.selectClassByUuid` and `Queries.selectTeacherByUuid` also select `schoolId`.
- `Queries.selectDayRowsByIdBetween(schoolId: EntityID<Int>, dayFrom, dayTo)` also filters by `DaysTable.schoolId`.
- `buildTimetable(db, schoolId: EntityID<Int>, dayFrom, dayTo, timetableRowsWhere)` passes `schoolId` to the day selection.

### Class timetable
- Look up the class (including `schoolId` and `bakalariId`) and check access. Then the existing `updatedAt` / `update=true` / TTL logic runs.
- Replace the commented-out code with `syncer.syncActual(schoolId = classRow[ClassesTable.schoolId].value, weekDate = monday, classBakalariIds = listOf(classBakalariId))`.
  Get `syncer` via `get<Syncer>()` at the start of `classRoutes()`. The `BakalariServerException` handling and `bakalariOnline` stay as they are.

### Teacher timetable
- First look up the teacher (including `schoolId`) and check access, only then deal with synchronization. Today it's the other way round.
- Classes to update: only classes of the teacher's school. The condition must have the shape
  `(ClassesTable.schoolId eq schoolId) and (ActualUpdatesTable.classId.isNull() or (<update> and (ActualUpdatesTable.updatedAt lessEq cutoff)))`,
  i.e. **no** `orWhere` appended to the query: it would bypass the school condition.
- Sync: `syncer.syncActual(schoolId, monday, classBakaIdsToUpdate)`.
- Fallback when Bakaláři is down (`enoughCachedData`): count only the school's classes and their `actual_updates` for the given week.
- `dataTimestamp` (oldest `updated_at`): also only over the school's classes (join `ActualUpdatesTable` → `ClassesTable`, filter by `schoolId`).
  When there is no row, don't call `error(...)`; throw `apiException(HttpStatusCode.BadGateway, "No timetable data available")`.

## Acceptance criteria
- [ ] The endpoints match the table above; `GET /teachers` and `GET /school/...` no longer exist.
- [ ] Every endpoint that returns a class, a teacher or a timetable checks access via `hasSchoolAccess`; without access it returns the same 404 as for a nonexistent entity.
- [ ] No Exposed query in the routes runs outside `db.transaction` (including iterating the results).
- [ ] Timetables use only the days and classes of the entity's school; the school condition in the teacher timetable can't be bypassed by `orWhere`.
- [ ] On-demand sync is enabled in both timetable endpoints; no commented-out synchronization code is left.
- [ ] The JSON response shape is unchanged (DTOs unchanged).
- [ ] The diff touches only files from "Scope".

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
rg -n '//\s*syncer' server/src/main/kotlin/cz/jeme/bacache/routing/   # must be empty
rg -n 'get\("/' server/src/main/kotlin/cz/jeme/bacache/routing/        # list of endpoints for the report
```
Known failures on base branch: –

## Report

**Result:** done
**Branch:** agent/005-multischool-api (commits: ef85938 issue translation, 74097c3 implementation, 5595ad1 consistent 404 for `/schools/{schoolUuid}/classes`)

### What I did
- Backed up the original branch (built on the rewritten history of `multischool`) as `backup/005-multischool-api-original`, deleted it and created a new one from the current `multischool`. The English translation of the issue is the first commit; the work from the original branch was cherry-picked (`5f527e6`, `620869f`).
- New `util/SchoolAccessUtil.kt` with `hasSchoolAccess(userUuid, schoolId)` (join on `UsersTable`, `limit(1)`).
- `SchoolRouting.kt`: fixed `GET /schools` (`.map` inside the transaction), moved `GET /schools/{schoolUuid}/classes`, added `GET /schools/{schoolUuid}/teachers`.
- `ClassRouting.kt`: access check, only the days of the class's school, on-demand sync re-enabled via `Syncer.syncActual`.
- `TeacherRouting.kt`: removed `GET /teachers`, query inside a transaction, access verified before synchronization, classes/fallback/`dataTimestamp` restricted to the school, no `orWhere`; empty `dataTimestamp` → 502.
- `TimetableUtil.kt`: `schoolId` in `selectClassByUuid`/`selectTeacherByUuid` (and `bakalariId` for the class); `selectDayRowsByIdBetween` and `buildTimetable` filter by school.

### Verification
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin` → OK (tasks were UP-TO-DATE from cache, no errors or warnings)
- `rg '//\s*syncer' routing/` → empty
- Endpoints: `/schools`, `/schools/{uuid}`, `/schools/{schoolUuid}/classes`, `/schools/{schoolUuid}/teachers`, `/classes/{uuid}`, `/classes/{uuid}/timetable/actual/{date}`, `/teachers/{uuid}`, `/teachers/{uuid}/timetable/actual/{date}` (+ untouched `/`, `/auth/*`, `/invite/{token}`, `/user`)
- reviewer → no blocking findings

### Decisions
- `selectClassByUuid` extended with `bakalariId` so the sync can be called without another query.
- Local `getClassOrThrow` removed (it couldn't be called with the transaction context); the logic is directly in the route.
- `update` condition in the teacher timetable: `if (updateWantedByClient) updatedAt lessEq cutoff else Op.FALSE` inside one parenthesis.
- The former 422 "No class with uuid" is now a 404 "Class not found".

### Not verified
- Runtime behavior (access, on-demand sync, Bakaláři outage) – can't be run here.

### Questions / notes
- At the human's instruction (temporary scope extension), `GET /schools/{schoolUuid}/classes` returns 404 "School not found" for a nonexistent school or a school without access, same as `/schools/{schoolUuid}/teachers`.
- The web (issue 007) now calls the nonexistent `/classes` and `/teachers` – expected.
