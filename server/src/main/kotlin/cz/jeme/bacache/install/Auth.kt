package cz.jeme.bacache.install

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.db.InvitationsTable
import cz.jeme.bacache.model.db.OAuthStateTable
import cz.jeme.bacache.service.JwtService
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.TurnstileService
import cz.jeme.bacache.util.apiException
import io.ktor.client.*
import io.ktor.http.*
import io.ktor.http.auth.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.util.*
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import org.koin.ktor.ext.get
import kotlin.time.Clock
import kotlin.uuid.Uuid

fun Application.configureAuth() {
    install(Authentication) {
        googleOAuth(this@configureAuth)
        sessionJwt(this@configureAuth)
    }
}

private fun AuthenticationConfig.googleOAuth(app: Application) {
    val settings = app.get<SystemSettingsService>()
    val httpClient = app.get<HttpClient>()
    val db = app.get<DatabaseRegistry>()
    val turnstile = app.get<TurnstileService>()
    val cfg = app.environment.config

    oauth("auth-oauth-google") {
        urlProvider = { "${settings.baseUrl}/auth/google/callback" }
        providerLookup = {
            OAuthServerSettings.OAuth2ServerSettings(
                name = "google",
                authorizeUrl = "https://accounts.google.com/o/oauth2/auth",
                accessTokenUrl = "https://oauth2.googleapis.com/token",
                requestMethod = HttpMethod.Post,
                clientId = cfg.property("auth.google.oauth_client_id").getString(),
                clientSecret = cfg.property("auth.google.oauth_client_secret").getString(),
                defaultScopes = listOf("openid", "email", "profile"),
                nonceManager = StatelessHmacNonceManager(
                    cfg.property("auth.google.oauth_nonce_secret").getString().toByteArray()
                ),
                onStateCreated = suspend { call, state ->
                    verifyTurnstile(turnstile, call.request.cookies["cf_turnstile"])
                    call.request.queryParameters["invite"]?.let { inviteToken ->
                        bindInvitationToState(db, inviteToken, state)
                    }
                }
            )
        }
        client = httpClient
    }
}

private suspend fun verifyTurnstile(turnstile: TurnstileService, token: String?) {
    if (!turnstile.verifyToken(token)) {
        apiException(HttpStatusCode.Unauthorized, "Missing or invalid turnstile token")
    }
}

/**
 * Finds a valid invitation and links it to the OAuth state.
 */
private fun bindInvitationToState(db: DatabaseRegistry, inviteToken: String, state: String) {
    db.transaction {
        val invitationId = InvitationsTable.select(InvitationsTable.id)
            .where {
                (InvitationsTable.token eq inviteToken) and
                        (InvitationsTable.expiresAt greaterEq Clock.System.now()) and
                        (InvitationsTable.usedAt eq null)
            }
            .limit(1).singleOrNull()
            ?.get(InvitationsTable.id) ?: apiException(
            HttpStatusCode.BadRequest,
            FieldErrorCause("Invalid invite token")
        )

        OAuthStateTable.upsert(OAuthStateTable.invitationId) {
            it[this.state] = state
            it[this.invitationId] = invitationId
            it[createdAt] = Clock.System.now()
        }
    }
}

private fun AuthenticationConfig.sessionJwt(app: Application) {
    val jwtService = app.get<JwtService>()

    jwt("session-jwt") {
        realm = "Access to protected routes"
        verifier(jwtService.verifier)

        authHeader { call ->
            val cookieValue = call.request.cookies["session"]
            if (!cookieValue.isNullOrBlank()) {
                HttpAuthHeader.Single("Bearer", cookieValue)
            } else null
        }

        validate { credential ->
            val sub = credential.payload.subject
            if (!sub.isNullOrBlank() && runCatching { Uuid.parse(sub) }.isSuccess) {
                JWTPrincipal(credential.payload)
            } else null
        }
    }
}
