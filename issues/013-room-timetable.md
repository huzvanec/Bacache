---
id: 013
title: Room timetables
status: review
base_branch: master
model_hint: sonnet
depends_on: []
---

## Context
The app shows actual (weekly) timetables of classes and teachers. Rooms are prepared in the UI but disabled. Bakaláři
only gives us class timetables, so a teacher timetable is assembled in reverse: make sure the actual timetables of all
classes of the school are cached for the week, then select the lessons with `teacher_id = X`. A room timetable is the
same with `room_id = X`. The data already exists (`actual_lessons.room_id`, `rooms`), so no sync changes and no
migration are needed.

Read:
- `server/.../routing/TeacherRouting.kt`: `GET /teachers/{uuid}` and `GET /teachers/{uuid}/timetable/actual/{date}`.
  The second one is the template. Most of its body (finding stale classes, syncing them, the fallback when Bakaláři is
  down, the oldest `updated_at` as `data_timestamp`) has nothing to do with teachers.
- `server/.../routing/ClassRouting.kt`, `routing/SchoolRouting.kt` (`/schools/{schoolUuid}/teachers`)
- `server/.../util/TimetableUtil.kt` (`Queries.selectTeacherByUuid`, `buildTimetable`)
- `server/.../model/answer/BacacheTeacherTimetable.kt`, `BacacheRoom.kt`, `model/db/RoomsTable.kt`
- `server/.../service/SystemSettingsService.kt` (`teacherActualTimetableTtl`), `Modules.kt`, `Application.kt`
- `web/src/routes/timetable/+page.svelte`: the `room` type already exists (`timetableTypes`, `MIN_DATA_AGE_MINUTES`,
  `WARNING_DATA_AGE_MINUTES`), but `fetchTimetable` and the options effect throw for it and the "Místnost" button is
  `disabled`.
- `web/src/lib/components/lesson/lesson.svelte` (`groupAbbrev` throws for `room`)
- `web/src/lib/api.svelte.ts`, `web/src/types/timetable.d.ts`

## Goal
A user with access to a school can pick "Místnost", choose a room of that school and see its actual weekly timetable.
It behaves like a teacher timetable. The school-wide sync logic is shared by the teacher and room routes and not copied.

## Scope
- `server/src/main/kotlin/cz/jeme/bacache/`: a new service, new `routing/RoomRouting.kt`, new
  `model/answer/BacacheRoomTimetable.kt`, `routing/TeacherRouting.kt` (refactor onto the service),
  `routing/SchoolRouting.kt`, `util/TimetableUtil.kt`, `Modules.kt`, `Application.kt`
- `web/src/routes/timetable/+page.svelte`, `web/src/lib/components/lesson/lesson.svelte`, `web/src/lib/api.svelte.ts`,
  `web/src/types/timetable.d.ts`
- Root `CLAUDE.md`, only the first paragraph: "(later also rooms)" is no longer true.
- This issue file (report)

## Out of scope
- `Syncer.kt`, migrations, `application.conf`, `system_settings` keys. No new TTL setting.
- `ClassRouting.kt`. A class timetable syncs one class, so it doesn't use the shared service.
- Permanent timetables, lesson topics, timetable changes (`change_type`).
- Redesigning `lesson.svelte`. In the room view the lesson still shows its room, like the teacher view still shows its
  teacher.
- `bruno/`.

## Design / decisions

**1. Shared service for "the whole school for one week".** Move the school-wide part of the teacher timetable route
into a new service `service/SchoolWeekService.kt`, registered in `serviceModule` with `singleOf`:

```kotlin
class SchoolWeekService(
    private val db: DatabaseRegistry,
    private val syncer: Syncer,
    private val settings: SystemSettingsService
) : Service {
    data class SchoolWeekData(val bakalariOnline: Boolean?, val dataTimestamp: Instant)

    /** Makes sure the actual timetables of all classes of the school are cached for the week starting on [monday]. */
    suspend fun ensureWholeSchoolWeek(schoolId: EntityID<Int>, monday: LocalDate, update: Boolean): SchoolWeekData
}
```

The body is the current code from `TeacherRouting.kt`, moved, not rewritten: classes with no `actual_updates` row for
the week (plus, when `update` is true, rows older than `teacherActualTimetableTtl`) get synced; when Bakaláři fails,
check that every class of the school has data for the week, otherwise throw `502`; `dataTimestamp` = the oldest
`updated_at` of the school's classes for the week, `502` when there is none. Keep the existing comments, and the
`apiException` calls (StatusPages maps them the same way from a service).

One deliberate change: when there is nothing to sync, don't call `syncer.syncActual` and return
`bakalariOnline = null`. Today the teacher route reports `true` in that case although it never contacted Bakaláři.
`null` is what the class route returns when it serves from the cache, and the web only reacts to `false`.

Both teacher and room timetables use `teacherActualTimetableTtl`. The TTL is about refreshing all classes of the school,
which is the same work for both, and a refresh for one benefits the other. Don't rename the property or the key.

Duplicating the remaining route code (lookup by UUID, access check, `buildTimetable` with a different `where`,
building the DTO) is fine. It is short and follows the existing pattern of one routing file per entity.

**2. Server API**, mirroring the teacher endpoints. All of them inside `authenticate("session-jwt")`, `404` when the
room doesn't exist or the user has no access to its school (same message style as the teacher routes: `"Room not found"`).

| Endpoint | Response |
|---|---|
| `GET /schools/{schoolUuid}/rooms` | `BacacheRoom[]` of the school |
| `GET /rooms/{uuid}` | `BacacheRoom` |
| `GET /rooms/{uuid}/timetable/actual/{date}?update=true\|false` | `BacacheRoomTimetable` |

- `TimetableUtil.Queries.selectRoomByUuid` like `selectTeacherByUuid`.
- `BacacheRoomTimetable` like `BacacheTeacherTimetable`, with `val room: BacacheRoom` (JSON key `room`).
- Lesson filter: `ActualLessonsTable.roomId eq roomId`.
- Register `roomRoutes()` in `Application.kt` next to `teacherRoutes()`.

**3. Web.**
- `types/timetable.d.ts`: `interface RoomTimetable extends Timetable { room: Room; }`.
- `api.svelte.ts`: `fetchSchoolRooms(schoolUuid)` like `fetchSchoolTeachers`. Sort by `abbreviation`, null-safe
  (missing abbreviation last), with `{ numeric: true }`, so that room `2` comes before `10`.
- `+page.svelte`:
  - `fetchTimetable`: `room` → endpoint `rooms`. While there, make the `.json<…>()` type `Timetable` instead of
    `ClassTimetable`.
  - Options effect: `room` → `fetchSchoolRooms`.
  - Enable the "Místnost" button.
  - Combo list item for a room: the abbreviation, and when the room has a `name` different from the abbreviation,
    the name after it in muted text (`text-muted-foreground`). The trigger keeps showing the abbreviation only.
  - Loading text: for `room` show `Rozvrh místnosti může trvat déle...` (the teacher text stays).
- `lesson.svelte`: `groupAbbrev` for `room` works like for `teacher` (a room hosts lessons of several classes).

## Acceptance criteria
- [x] `SchoolWeekService` exists and `TeacherRouting.kt` uses it. The teacher timetable endpoint returns the same data
      as before, except `bakalari_online: null` when nothing needed syncing.
- [x] The three room endpoints exist, return `404` without access to the room's school, and never expose `id` or
      `bakalari_id`.
- [x] No school-wide sync logic is duplicated between `TeacherRouting.kt` and `RoomRouting.kt`.
- [x] Server DTO `BacacheRoomTimetable` and web type `RoomTimetable` match.
- [x] On the web, "Místnost" is enabled. Selecting it loads the school's rooms, a room's timetable and the "Aktualizovat"
      button work like for teachers, and the selection is kept in the URL (`?room=…`) and in `localStorage`
      (the existing code does this per type, so it should only need the fetches).
- [x] `lesson.svelte` doesn't throw for `room`.
- [x] Root `CLAUDE.md` no longer says rooms come later.

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
pnpm -C web check && pnpm -C web lint && pnpm -C web build
```
Known failures on base branch: –

The human tests it by hand afterwards (a teacher and a room in the same week, Bakaláři offline fallback, a school
without access).

## Report

**Result:** done
**Branch:** agent/013-room-timetable (commits: ee9a30d, ee0787a, 4074176, 0f79eb2, 7c508b7, 6136827, 571b778, 0c35336, 7d4fe43, 483e107, + this report update)

### What I did
- [`service/SchoolWeekService.kt`](../server/src/main/kotlin/cz/jeme/bacache/service/SchoolWeekService.kt): new service with
  `ensureWholeSchoolWeek(schoolId, monday, update)`. It holds the school-wide sync moved from `TeacherRouting.kt`: stale or
  missing classes, the Bakaláři-offline fallback, and the oldest `updated_at`. When there's nothing to sync it doesn't call
  the syncer and returns `bakalariOnline = null`. It's registered in `serviceModule`.
- `routing/TeacherRouting.kt`: the timetable route now calls the service. Its response is the same as before, except
  `bakalari_online: null` when nothing needed syncing.
- New `routing/RoomRouting.kt` with `GET /rooms/{uuid}` and `GET /rooms/{uuid}/timetable/actual/{date}?update=`, registered in
  `Application.kt`. New `model/answer/BacacheRoomTimetable.kt` with the `room` key. New
  `TimetableUtil.Queries.selectRoomByUuid`. New `GET /schools/{schoolUuid}/rooms` in `SchoolRouting.kt`.
  All of them are behind `session-jwt` and return 404 without access. They expose only `uuid`, `abbreviation` and `name`.
- Web:
  - `RoomTimetable` type.
  - `fetchSchoolRooms`, sorted by abbreviation, null-safe, with `numeric: true`.
  - In `+page.svelte`: the `rooms` endpoint, `.json<Timetable>()`, the room options, the "Místnost" button enabled, the
    room name in muted text in the combo list, and the room loading text.
  - In `lesson.svelte`: `groupAbbrev` handles `room` like `teacher`.
- Root `CLAUDE.md`: "class / teacher / room" instead of "(later also rooms)".
- Added to the scope by the human after the first report:
  - On desktop (`lg`), the combo trigger is wider (`lg:w-56`) for teachers and rooms. For a teacher it shows the full
    name. For a room it shows the abbreviation and then the name in muted text, like the list does. On mobile the
    trigger shows only the abbreviation; the full names appear only in the list that opens.
  - The lesson detail first showed full group names. After the human tested it, they asked to go back to
    abbreviations, so it is unchanged from `master`.
  - In the lesson detail, the room is shown in the same style: the abbreviation, then the name in muted text without
    parentheses. The name is hidden when it equals the abbreviation.

### Verification
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain` → BUILD SUCCESSFUL, no warnings.
- `pnpm -C web check` → 0 errors, 4 warnings. All 4 are in `google-button.svelte`, which this issue doesn't touch.
- `pnpm -C web lint` → OK
- `pnpm -C web build` → OK
- I ran the three web commands again after each round of the scope addition. The results are the same each time.
- reviewer → no blocking findings. Its optional suggestions:
  - `RoomTimetable` isn't used anywhere. Neither is `TeacherTimetable`; the issue asks for the type only to match the DTO.
  - The search value gets `null-…` for entities without an abbreviation or name. This was already the case for classes
    and teachers.
  
  I left both as they are.

### Decisions
- In `SchoolWeekService` I reworded two existing Czech comments slightly. They talked about "učitelský rozvrh" and "tímhle
  učitelem", and the service is no longer teacher-only. I also added one comment explaining why the sync is skipped.
- The room name in the combo list is separated from the abbreviation by the whitespace between the template tags.
  Svelte keeps it as one space, so I didn't add a margin.

- If a teacher has no `name`, the desktop trigger falls back to the abbreviation. A room whose name is missing, or
  is the same as its abbreviation, shows only the abbreviation. Classes keep showing the abbreviation on desktop.

### Not verified
- Everything at runtime, which a human has to test:
  - a teacher and a room timetable in the same week (the second one shouldn't sync again);
  - the fallback when Bakaláři is offline;
  - a school without access (404);
  - how the room list looks and how it sorts;
  - that `?room=…` and `localStorage` persist the selection;
  - the desktop combo trigger with long names (it truncates them).

### Questions / notes
- `pnpm install --frozen-lockfile` brought `node_modules` in line with the lockfile. The lockfile itself didn't change.
