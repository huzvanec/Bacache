# Server (`:server`)

A Ktor application in the package `cz.jeme.bacache`. Entry point: `Application.module()` in `Application.kt` – installs plugins,
runs Flyway migrations, loads the school configuration, registers routes and schedules synchronization with Bakaláři.

Verification: the Gradle command from the "Verification" section of the root `CLAUDE.md` (run it from the repo root).

## Stack and versions

| Library | Watch out for |
|---|---|
| Kotlin (JVM 25) | `kotlin.uuid.Uuid`, `kotlin.time.Clock`, `kotlin.time.Instant` – **not** `kotlinx.datetime.Clock/Instant`. Dates and times: `kotlinx.datetime.LocalDate`, `LocalTime`, `DayOfWeek`. |
| Ktor | Netty server, CIO client. Configuration in HOCON `src/main/resources/application.conf` (values from env variables). |
| Exposed 1.x | Packages **`org.jetbrains.exposed.v1.core.*`** and **`org.jetbrains.exposed.v1.jdbc.*`**. The old `org.jetbrains.exposed.sql.*` doesn't exist. We use only the DSL, no DAO entities. |
| Flyway | Migrations in `src/main/resources/db/migration/`, run at startup. |
| Koin | Modules in `Modules.kt`, installation in `install/Koin.kt`. |
| kotlinx.serialization | JSON (`encodeDefaults = true`, `ignoreUnknownKeys = true`) + HOCON for `schools.conf`. |

## Package structure

| Package | Contents |
|---|---|
| `install/` | Ktor plugin configuration (`configureX()`), called from `Install.kt`. Auth, CORS, rate limit, StatusPages. |
| `routing/` | Routes as extension functions `fun Routing.xRoutes()`, registered in `Application.module()`. |
| `service/` | Services (`class XService(...) : Service`), registered in `serviceModule` in `Modules.kt`. |
| `repository/` | Repositories (`: Repository`), registered in `repositoryModule`. So far only `SystemSettingsRepository`. |
| `model/answer/` | **Output DTOs** of the API (`@Serializable data class BacacheX`). JSON keys in `snake_case` via `@SerialName`. |
| `model/answer/error/` | Error response structure (`ErrorResponseDTO`, `FieldErrorCause`, `GenericErrorCause`). |
| `model/bakalari/` | **Input DTOs** from the Bakaláři API + custom serializers (`IdCachingSerializer`, `BakalariIdCachingSerializer`). |
| `model/config/` | Structure of `schools.conf`. |
| `model/db/` | Exposed tables `object XTable : IntIdTable("x")`. |
| `util/` | Helpers: errors, parameter parsing, DB helpers, working with weeks, building the timetable (`TimetableUtil`). |

## Conventions

**Routes**
- Protected endpoints belong inside `authenticate("session-jwt") { ... }`. Get the user via `requireUserAuthUuid()`.
- Parse parameters with the helpers from `util/RoutingUtils.kt`: `parseUuidOrThrow("name")`, `parseDateOrThrow("name")`.
- Throw errors via `apiException(HttpStatusCode.X, FieldErrorCause("…"))` or `apiException(status, "message")`.
  Never return an error by hand via `call.respond(status, …)` – `install/StatusPages.kt` handles the mapping.
- Get dependencies in a route via `get<T>()` from `org.koin.ktor.ext.get` at the start of the `xRoutes()` function.
- Externally the API exposes only `uuid`. Never return the internal `id` (int) or `bakalari_id`.

**Database**
- All queries run inside `db.transaction { ... }` (`DatabaseRegistry`), never via a bare `transaction(db)`.
- Upsert returning the ID: `upsertAndGetId(...)` from `util/DatabaseUtils.kt`. `uuid` is generated with `Uuid.random()` and excluded from the update (`onUpdateExclude = listOf(XTable.uuid)`).
- New table = a new `object` in `model/db/` **and** add it to the `TABLES` list in `src/migrator/.../MigrationGenerator.kt`.

**Logging:** `LoggerFactory.getLogger(X::class.java)` in a `companion object`. Don't log tokens or passwords.

## Migrations

The author wants full control over the schema. Existing migrations don't change (see "Boundaries" in the root `CLAUDE.md`).
- Create a new migration only when the issue asks for it. Write it by hand as `V<next number>__<description_snake_case>.sql`
  in the style of the existing migrations (`CREATE TABLE IF NOT EXISTS`, `SERIAL PRIMARY KEY`, `UNIQUE` directly on the column, foreign keys with `ON DELETE`/`ON UPDATE`).
  `./gradlew :server:generateMigration` needs a live DB, so it doesn't work here.
- The SQL schema and the table definition in `model/db/` must match (column names, nullability, unique, references).
- Migrations can use the Flyway placeholders `${legacySchoolName}`, `${legacyBakalariUrl}` and `${legacyBakalariFirstRefreshToken}`
  from `DatabaseRegistry.Placeholders`. Flyway expands `${` everywhere, comments included, so write it only for a real placeholder.
- When the issue contains a migration, say so at the start of the report. The author reviews it by hand.

## Bakaláři and synchronization

- The integration is in `service/Syncer.kt`. Login via `POST {url}/api/login` with `grant_type=refresh_token`.
- **Every login rotates the refresh token**: the new one is saved to the DB and the old one stops working. Don't add further
  login calls or parallel logins unless the issue asks for them. If the rotation breaks, the app loses access to Bakaláři.
- Class IDs can't be discovered from the API, they are configured by hand in `schools.conf` (`bakalari.class_ids`).
- The structure of Bakaláři responses is in the DTOs in `model/bakalari/`. Work from them; don't download external documentation.
