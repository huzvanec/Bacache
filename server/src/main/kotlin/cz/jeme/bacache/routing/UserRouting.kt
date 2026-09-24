package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.BacacheUser
import cz.jeme.bacache.model.db.UsersTable
import cz.jeme.bacache.util.UserAbbreviationUtil
import cz.jeme.bacache.util.apiException
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.ktor.ext.get
import org.slf4j.LoggerFactory
import kotlin.uuid.Uuid

fun Routing.userRoutes() {
    val db = get<DatabaseRegistry>()
    val logger = LoggerFactory.getLogger(javaClass)

    authenticate("session-jwt") {
        get("/user") {
            val principal = call.principal<JWTPrincipal>() ?: apiException(
                HttpStatusCode.Unauthorized,
                "JWT principal not present"
            )
            val uuid = Uuid.parseOrNull(principal.payload.subject) ?: apiException(
                HttpStatusCode.Unauthorized,
                "JWT invalid"
            )

            val userRow = db.transaction {
                UsersTable.select(
                    UsersTable.email,
                    UsersTable.name,
                    UsersTable.pictureUrl,
                    UsersTable.abbreviation
                ).where { UsersTable.uuid eq uuid }
                    .limit(1)
                    .firstOrNull()
            }
            if (userRow == null) {
                logger.error("User '$uuid' not found, but JWT token valid")
                apiException(HttpStatusCode.NotFound, "User not found")
            }

            val userName = userRow[UsersTable.name]

            val abbreviation = userRow[UsersTable.abbreviation] ?: UserAbbreviationUtil.generateUniqueAndUpdate(
                db,
                uuid,
                userName
            )

            val pictureUrlStr = userRow[UsersTable.pictureUrl]
            val pictureUrl = try {
                pictureUrlStr?.let { Url(it) }
            } catch (_: URLParserException) {
                logger.error("Invalid picture url in db: '$pictureUrlStr' for user '$uuid', removing")
                db.transaction {
                    UsersTable.update(where = { UsersTable.uuid eq uuid }) {
                        it[UsersTable.pictureUrl] = null
                    }
                }
                null
            }

            call.respond(
                BacacheUser(
                    uuid = uuid,
                    email = userRow[UsersTable.email],
                    name = userName,
                    abbreviation = abbreviation,
                    profilePictureUrl = pictureUrl
                )
            )
        }
    }
}
