package cz.jeme.bacache.routing

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.db.InvitationsTable
import cz.jeme.bacache.model.db.OAuthStateTable
import cz.jeme.bacache.model.db.SchoolAccessTable
import cz.jeme.bacache.model.db.UsersTable
import cz.jeme.bacache.service.JwtService
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.util.apiException
import cz.jeme.bacache.util.verifyGoogleJwt
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsertReturning
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.uuid.Uuid

fun Routing.googleAuthRoutes() {
    val config = get<ApplicationEnvironment>().config
    val db = get<DatabaseRegistry>()
    val jwt = get<JwtService>()
    val settings = get<SystemSettingsService>()

    get("/invite/{token}") {
        val inviteToken = call.parameters["token"] ?: apiException(
            HttpStatusCode.BadRequest,
            FieldErrorCause("Missing invite token")
        )

        val encodedToken = listOf("invite" to inviteToken).formUrlEncode()

        call.respondRedirect("/auth/google?$encodedToken")
    }

    authenticate("auth-oauth-google") {
        get("/auth/google") { }

        get("/auth/google/callback") {
            val principal = call.principal<OAuthAccessTokenResponse.OAuth2>() ?: apiException(
                HttpStatusCode.Unauthorized,
                FieldErrorCause("OAuth principal missing")
            )

            val state = principal.state ?: apiException(
                HttpStatusCode.Unauthorized,
                FieldErrorCause("OAuth principal missing 'state'")
            )

            val idToken = principal.extraParameters["id_token"] ?: apiException(
                HttpStatusCode.Unauthorized,
                FieldErrorCause("OAuth principal missing 'id_token'")
            )

            fun throwInvalidJwt(): Nothing {
                apiException(
                    HttpStatusCode.Unauthorized,
                    FieldErrorCause("Invalid Google JWT")
                )
            }

            val claims = verifyGoogleJwt(
                idToken,
                config.property("auth.google.oauth_client_id").getString()
            ) ?: throwInvalidJwt()

            val optDomain = claims["hd"]?.asString()
            val sub = claims["sub"]?.asString() ?: throwInvalidJwt()
            val email = claims["email"]?.asString() ?: throwInvalidJwt()
            val name = claims["name"]?.asString() ?: email.split("@").first().replace(".", " ")
            val optPicture = claims["picture"]?.asString()

            val userUuid = db.transaction {
                val userExists = UsersTable.select(byteLiteral(1))
                    .where {
                        UsersTable.googleSub eq sub
                    }.empty().not()

                val invite = if (userExists) null
                else {
                    // user does not exist, process invitation
                    val inviteRow = OAuthStateTable.join(
                        InvitationsTable,
                        JoinType.INNER,
                        OAuthStateTable.invitationId,
                        InvitationsTable.id
                    ).select(InvitationsTable.id, InvitationsTable.email, InvitationsTable.schoolId)
                        .where {
                            (OAuthStateTable.state eq state) and
                                    (InvitationsTable.usedAt eq null) and
                                    (InvitationsTable.expiresAt greaterEq Clock.System.now())
                        }.limit(1).firstOrNull() ?: apiException(
                        HttpStatusCode.Unauthorized,
                        FieldErrorCause("Unknown invite state (missing invitation)")
                    )
                    val invitationEmail = inviteRow[InvitationsTable.email]

                    if (email != invitationEmail) apiException(
                        HttpStatusCode.Unauthorized,
                        FieldErrorCause("Account email does not match")
                    )

                    val inviteId = inviteRow[InvitationsTable.id]

                    InvitationsTable.update(where = {
                        InvitationsTable.id eq inviteId
                    }) {
                        it[usedAt] = Clock.System.now()
                    }

                    OAuthStateTable.deleteWhere {
                        OAuthStateTable.state eq state
                    }

                    inviteId to inviteRow[InvitationsTable.schoolId] // pass back up
                }

                UsersTable.upsertReturning(
                    UsersTable.googleSub,
                    onUpdateExclude = listOf(
                        UsersTable.uuid,
                        UsersTable.invitationId,
                        UsersTable.name // customizable
                    ),
                    returning = listOf(UsersTable.id, UsersTable.uuid)
                ) {
                    it[this.googleSub] = sub
                    it[this.email] = email
                    it[this.name] = name
                    if (optPicture != null) it[this.pictureUrl] = optPicture

                    it[this.invitationId] = invite?.first
                    it[uuid] = Uuid.random()
                }.first().also { userRow ->
                    if (invite != null) {
                        SchoolAccessTable.insertIgnore {
                            it[this.schoolId] = invite.second
                            it[this.userId] = userRow[UsersTable.id]
                        }
                    }
                }[UsersTable.uuid]
            }

            val sessionToken = jwt.createSessionToken(userUuid, settings.sessionTokenTtl)
            val cookieAge = settings.sessionTokenTtl.inWholeSeconds.toInt()

            val cookieDomain = config.property("auth.cookie_domain").getString()

            val cookieSecure = settings.baseUrl.startsWith("https://")

            call.response.cookies.apply {
                append(
                    Cookie(
                        "session",
                        sessionToken,
                        httpOnly = true,
                        secure = cookieSecure,
                        path = "/",
                        maxAge = cookieAge,
                        domain = cookieDomain,
                        extensions = mapOf("SameSite" to "Lax"),
                    )
                )
                append(
                    Cookie(
                        "authenticated",
                        "true",
                        path = "/",
                        secure = cookieSecure,
                        maxAge = cookieAge,
                        domain = cookieDomain,
                        extensions = mapOf("SameSite" to "Lax")
                    )
                )
            }
            call.respondRedirect(settings.postAuthUrl)
        }
    }

    get("/auth/logout") {
        val cookieDomain = config.property("auth.cookie_domain").getString()

        call.response.cookies.apply {
            append(
                Cookie(
                    "session",
                    "",
                    httpOnly = true,
                    path = "/",
                    maxAge = 0,
                    domain = cookieDomain
                )
            )
            append(
                Cookie(
                    "authenticated",
                    "false",
                    path = "/",
                    maxAge = 0,
                    domain = cookieDomain
                )
            )
        }

        call.respond(HttpStatusCode.OK)
    }
}