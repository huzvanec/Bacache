# Server (`:server`)

Ktor aplikace v balíčku `cz.jeme.bacache`. Vstup: `Application.module()` v `Application.kt` – nainstaluje pluginy,
spustí Flyway migrace, načte konfiguraci škol, zaregistruje routy a naplánuje synchronizaci s Bakaláři.

Ověření: `./gradlew :server:compileKotlin :server:compileMigratorKotlin --console=plain` (spouštěj z kořene repa).

## Stack a verze – pozor na API

| Knihovna | Verze | Na co si dát pozor |
|---|---|---|
| Kotlin | 2.4, JVM 21 | `kotlin.uuid.Uuid`, `kotlin.time.Clock`, `kotlin.time.Instant` – **ne** `kotlinx.datetime.Clock/Instant`. Data a časy: `kotlinx.datetime.LocalDate`, `LocalTime`, `DayOfWeek`. |
| Ktor | 3.5 | Server Netty, klient CIO. Konfigurace v HOCON `src/main/resources/application.conf` (hodnoty z env proměnných). |
| Exposed | 1.x | Balíčky **`org.jetbrains.exposed.v1.core.*`** a **`org.jetbrains.exposed.v1.jdbc.*`**. Staré `org.jetbrains.exposed.sql.*` neexistuje. Používáme jen DSL, žádné DAO entity. |
| Flyway | 12 | Migrace v `src/main/resources/db/migration/`, spouští se při startu. |
| Koin | 4.2 | Moduly v `Modules.kt`, instalace v `install/Koin.kt`. |
| kotlinx.serialization | 1.11 | JSON (`encodeDefaults = true`, `ignoreUnknownKeys = true`) + HOCON pro `schools.conf`. |

## Struktura balíčků

| Balíček | Obsah |
|---|---|
| `install/` | Konfigurace Ktor pluginů (`configureX()`), volané z `Install.kt`. Auth, CORS, rate limit, StatusPages. |
| `routing/` | Routy jako extension funkce `fun Routing.xRoutes()`, registrované v `Application.module()`. |
| `service/` | Služby (`class XService(...) : Service`), registrované v `serviceModule` v `Modules.kt`. |
| `repository/` | Repozitáře (`: Repository`), registrované v `repositoryModule`. Zatím jen `SystemSettingsRepository`. |
| `model/answer/` | **Výstupní DTO** API (`@Serializable data class BacacheX`). JSON klíče `snake_case` přes `@SerialName`. |
| `model/answer/error/` | Struktura chybové odpovědi (`ErrorResponseDTO`, `FieldErrorCause`, `GenericErrorCause`). |
| `model/bakalari/` | **Vstupní DTO** z API Bakalářů + vlastní serializery (`IdCachingSerializer`, `BakalariIdCachingSerializer`). |
| `model/config/` | Struktura `schools.conf` (jen větev `multischool`). |
| `model/db/` | Exposed tabulky `object XTable : IntIdTable("x")`. |
| `util/` | Pomocné funkce: chyby, parsování parametrů, DB helpery, práce s týdny, sestavení rozvrhu (`TimetableUtil`). |

## Konvence

**Routy**
- Chráněné endpointy patří do `authenticate("session-jwt") { ... }`. Uživatele získáš přes `requireUserAuthUuid()`.
- Parametry parsuj helpery z `util/RoutingUtils.kt`: `parseUuidOrThrow("name")`, `parseDateOrThrow("name")`.
- Chyby vyhazuj přes `apiException(HttpStatusCode.X, FieldErrorCause("…"))` nebo `apiException(status, "message")`.
  Nikdy nevracej chybu ručně přes `call.respond(status, …)` – mapování zajišťuje `install/StatusPages.kt`.
- Závislosti v routě získávej přes `get<T>()` z `org.koin.ktor.ext.get` na začátku funkce `xRoutes()`.
- Navenek API vystavuje jen `uuid`. Nikdy nevracej interní `id` (int) ani `bakalari_id`.

**Databáze**
- Všechny dotazy běží uvnitř `db.transaction { ... }` (`DatabaseRegistry`), nikdy přes holé `transaction(db)`.
- Upsert s vrácením ID: `upsertAndGetId(...)` z `util/DatabaseUtils.kt`. `uuid` se generuje `Uuid.random()` a vylučuje se z update (`onUpdateExclude = listOf(XTable.uuid)`).
- Nová tabulka = nový `object` v `model/db/` **a** přidat ho do seznamu `TABLES` v `src/migrator/.../MigrationGenerator.kt`.

**Logování:** `LoggerFactory.getLogger(X::class.java)` v `companion object`. Neloguj tokeny ani hesla.

## Migrace – přísná pravidla

Autor chce mít nad schématem plnou kontrolu.
- Existující `V<n>__*.sql` **nikdy neměň** – běží v produkci.
- Novou migraci vytvoř jen tehdy, když to issue výslovně žádá. Napiš ji **ručně** jako `V<další číslo>__<popis_snake_case>.sql`
  ve stylu existujících migrací (`CREATE TABLE IF NOT EXISTS`, `SERIAL PRIMARY KEY`, `UNIQUE` přímo u sloupce, cizí klíče s `ON DELETE`/`ON UPDATE`).
- Schéma v SQL a definice tabulky v `model/db/` musí odpovídat (názvy sloupců, nullability, unique, reference).
- `./gradlew :server:generateMigration` nespouštěj (potřebuje živou DB). `VX__generated.sql` nikdy necommituj.
- Migrace můžou používat Flyway placeholdery `${legacy...}` z `DatabaseRegistry.Placeholders`.
- V reportu vždy zdůrazni, že issue obsahuje migraci – autor ji musí zkontrolovat ručně.

## Bakaláři a synchronizace

- Integrace je v `service/Syncer.kt` (na `master` jako `service/sync/SyncerService.kt`). Login přes `POST {url}/api/login` s `grant_type=refresh_token`.
- **Každý login rotuje refresh token** – nový se uloží do DB a starý přestane platit. Nepřidávej žádná další volání loginu
  ani paralelní loginy bez výslovného zadání. Rozbití rotace = aplikace ztratí přístup k Bakalářům.
- ID tříd nejde z API zjistit; konfigurují se ručně (`BAKALARI_CLASS_IDS` na `master`, `schools.conf` na `multischool`).
- Struktura odpovědí Bakalářů: viz `model/bakalari/` a dokumentace https://github.com/bakalari-api/bakalari-api-v3
  (z sandboxu nedostupná – spoléhej na existující DTO).
