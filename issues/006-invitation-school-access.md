---
id: 006
title: "Multischool: invitation grants access to its school"
status: review
base_branch: multischool
model_hint: sonnet
depends_on: [005]
---

## Context
Since the V11 migration, every invitation has a mandatory `invitations.school_id`: the first school the invited user
gets access to. Access is stored in `school_access` (one row per user and school, unique `(school_id, user_id)`).
All timetable endpoints check it since issue 005, and `GET /schools` returns only schools from `school_access`.

Registration doesn't use it yet: `GET /auth/google/callback` in `routing/GoogleAuthRouting.kt` validates the invitation
of a new user, marks it as used and creates the user, but adds no `school_access` row. A newly registered user therefore
sees no school at all.

`InviteService.generateInviteToken` doesn't set `schoolId` either, so its insert would fail on `NOT NULL`.
It isn't called from anywhere yet (the author creates invitations by hand in the DB), but it must stay usable.

More schools are added to a user by the author by hand with SQL; that is not part of this issue.

Files to read (under `server/src/main/kotlin/cz/jeme/bacache/`): `routing/GoogleAuthRouting.kt`,
`service/InviteService.kt`, `model/db/InvitationsTable.kt`, `model/db/SchoolAccessTable.kt`, `model/db/UsersTable.kt`,
`util/DatabaseUtils.kt`.

## Goal
A user who registers with an invitation gets access to the invitation's school in the same transaction.
`InviteService` creates invitations with a school.

## Scope
- `server/src/main/kotlin/cz/jeme/bacache/routing/GoogleAuthRouting.kt`
- `server/src/main/kotlin/cz/jeme/bacache/service/InviteService.kt`

## Out of scope
- Any endpoint or UI for creating invitations or managing access.
- Login of an existing user (`userExists == true`): no change, no access is added or removed.
- Cookies, JWT, OAuth configuration, the `/invite/{token}` redirect.
- Migrations and DB tables.

## Design / decisions

### Registration (`GET /auth/google/callback`)
Everything stays in the existing single `db.transaction`, so a failed step rolls back the whole registration.

1. In the invitation query of a new user, also select `InvitationsTable.schoolId` and keep it next to `inviteId`
   (e.g. return a small pair / data class from the `else` branch instead of only the ID).
2. Add `UsersTable.id` to the `returning` list of `UsersTable.upsertReturning(...)`, so the user's internal ID is available.
3. Only when the user is new (the invitation branch ran), insert into `SchoolAccessTable` the pair
   (invitation's `schoolId`, new user's `id`) via `insertIgnore`. `insertIgnore` keeps a repeated callback from failing
   on the unique index.
4. The route still returns / redirects exactly as before.

### `InviteService`
Change the signature to `generateInviteToken(email: String, schoolId: Int, ttl: Duration): String` and set
`it[this.schoolId] = schoolId` in the insert. Nothing else changes there. It has no callers, so no call site needs updating.

## Acceptance criteria
- [ ] A new user registered with an invitation gets exactly one `school_access` row for the invitation's school, in the same transaction as the user creation.
- [ ] The login of an existing user doesn't touch `school_access`.
- [ ] `InviteService.generateInviteToken` takes `schoolId` and sets it on the invitation.
- [ ] The diff touches only files from "Scope".

## Verification
```bash
./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain
```
Known failures on base branch: –

## Report

**Result:** done
**Branch:** agent/006-invitation-school-access (commits: 5077a34, e46d038)

### What I did
- `GoogleAuthRouting.kt`: the invitation query also selects `schoolId` and returns a pair (invitation ID, school ID). `UsersTable.id` was added to `returning` of the upsert. For a new user only, a `SchoolAccessTable.insertIgnore` row is inserted in the same `db.transaction`.
- `InviteService.kt`: `generateInviteToken(email, schoolId, ttl)` sets `schoolId` on the invitation.

### Verification
- `./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain` → OK
- reviewer → no blocking findings (suggestion: a data class instead of a pair, optional per the issue)

### Decisions
- Used a plain `Pair`, as the issue allows.

### Not verified
- Runtime behavior: registration against a real DB (one `school_access` row, no change on login of an existing user).

### Questions / notes
- –
