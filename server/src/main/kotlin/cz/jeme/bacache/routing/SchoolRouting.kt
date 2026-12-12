package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheSchool
import cz.jeme.bacache.model.db.SchoolAccessTable
import cz.jeme.bacache.model.db.SchoolsTable
import cz.jeme.bacache.model.db.UsersTable
import cz.jeme.bacache.util.apiException
import cz.jeme.bacache.util.parseUuidOrThrow
import cz.jeme.bacache.util.requireUserAuthUuid
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.ktor.ext.get

fun Routing.schoolRoutes() {
    val db = get<DatabaseRegistry>()

    authenticate("session-jwt") {
        get("/schools") {
            val userUuid = requireUserAuthUuid()

            val accessibleSchools = db.transaction {
                SchoolsTable.join(
                    SchoolAccessTable,
                    JoinType.INNER,
                    SchoolsTable.id,
                    SchoolAccessTable.schoolId
                ).join(
                    UsersTable,
                    JoinType.INNER,
                    SchoolAccessTable.userId,
                    UsersTable.id
                ).select(
                    SchoolsTable.uuid,
                    SchoolsTable.name
                ).where {
                    UsersTable.uuid eq userUuid
                }
            }.map {
                BacacheSchool(
                    uuid = it[SchoolsTable.uuid],
                    name = it[SchoolsTable.name]
                )
            }

            call.respond(accessibleSchools)
        }

        get("/schools/{uuid}") {
            val schoolUuid = parseUuidOrThrow()
            val userUuid = requireUserAuthUuid()

            val schoolRow = db.transaction {
                SchoolsTable.join(
                    SchoolAccessTable,
                    JoinType.INNER,
                    SchoolsTable.id,
                    SchoolAccessTable.schoolId
                ).join(
                    UsersTable,
                    JoinType.INNER,
                    SchoolAccessTable.userId,
                    UsersTable.id
                ).select(SchoolsTable.uuid, SchoolsTable.name)
                    .where {
                        (UsersTable.uuid eq userUuid) and (SchoolsTable.uuid eq schoolUuid)
                    }.limit(1).singleOrNull()
            } ?: apiException(HttpStatusCode.NotFound, "School not found")

            val school = BacacheSchool(
                uuid = schoolRow[SchoolsTable.uuid],
                name = schoolRow[SchoolsTable.name]
            )

            call.respond(school)
        }
    }
}