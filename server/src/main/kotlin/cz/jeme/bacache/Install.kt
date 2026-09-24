package cz.jeme.bacache

import cz.jeme.bacache.model.answer.error.ErrorResponseDTO
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.answer.error.cause.GenericErrorCause
import cz.jeme.bacache.model.db.InvitationsTable
import cz.jeme.bacache.model.db.OAuthStateTable
import cz.jeme.bacache.service.JwtService
import cz.jeme.bacache.service.SystemSettingsService
import cz.jeme.bacache.service.TurnstileService
import cz.jeme.bacache.util.ApiException
import cz.jeme.bacache.util.apiException
import cz.jeme.bacache.util.ip
import io.ktor.client.*
import io.ktor.http.*
import io.ktor.http.auth.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.config.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.util.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.ktor.plugin.Koin
import org.slf4j.LoggerFactory
import java.util.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

fun Application.installPlugins() {
    install(ContentNegotiation) {
        json(Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        })
    }

    install(RateLimit) {
        fun RateLimitProviderConfig.requestKeyIp() = requestKey { call -> call.request.ip }

        global {
            // limit requests per second per IP
            rateLimiter(limit = 20, refillPeriod = 1.seconds)
            requestKeyIp()
        }
    }

    install(Koin) {
        modules(
            module {
                single { this@installPlugins } bind Application::class
                single { environment } bind ApplicationEnvironment::class
                single { environment.config } bind ApplicationConfig::class
            },
            module {
                single<DatabaseRegistry> {
                    val config = get<ApplicationConfig>()

                    DatabaseRegistry(
                        url = config.property("db.url").getString(),
                        driver = config.property("db.driver").getString(),
                        user = config.property("db.user").getString(),
                        password = config.property("db.password").getString()
                    )
                }
            },
            httpModule,
            repositoryModule,
            serviceModule
        )
    }

    val settings = this@installPlugins.get<SystemSettingsService>()
    val httpClient = this@installPlugins.get<HttpClient>()
    val db = this@installPlugins.get<DatabaseRegistry>()
    val turnstile = this@installPlugins.get<TurnstileService>()
    val cfg = this@installPlugins.environment.config

    install(Authentication) {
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
                        val turnstileToken = call.request.cookies["cf_turnstile"]
                        if (!turnstile.verifyToken(turnstileToken)) {
                            apiException(HttpStatusCode.Unauthorized, "Missing or invalid turnstile token")
                        }

                        call.request.queryParameters["invite"]?.let { inviteToken ->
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
                    }
                )
            }
            client = httpClient
        }

        jwt("session-jwt") {
            val jwtService = this@installPlugins.get<JwtService>()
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

                if (!sub.isNullOrBlank() && runCatching { UUID.fromString(sub) }.isSuccess) {
                    JWTPrincipal(credential.payload)
                } else null
            }
        }
    }

    install(CORS) {
        val logger = LoggerFactory.getLogger(javaClass)
        val hosts = cfg.property("settings.cors_hosts").getString().split(',')

        hosts.mapNotNull {
            if (!it.contains("://")) {
                logger.warn("CORS host missing scheme: '$it', skipping.")
                return@mapNotNull null
            }
            it.split("://")
        }.groupBy(
            keySelector = { it[1] },
            valueTransform = { it[0] }
        ).forEach { (host, schemes) ->
            allowHost(host, schemes)
        }

        anyMethod()

        allowCredentials = true
    }

    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(cause.status, cause.toDTO())
        }

        val clientErrorCause = GenericErrorCause("The request is malformed or incorrectly formatted.")
        val serverErrorCause = GenericErrorCause("Internal server error occurred.")

        fun statusToErrorCause(status: HttpStatusCode) = when (status.value) {
            in 400..499 -> clientErrorCause
            else -> serverErrorCause
        }

        exception<Throwable> { call, caught ->
            val status = defaultExceptionStatusCode(caught) ?: HttpStatusCode.InternalServerError
            val errorCause = statusToErrorCause(status)
            if (errorCause === serverErrorCause) {
                // not in range 400..499, log the exception
                this@installPlugins.log.error("An exception occurred:", caught)
            }
            call.respond(
                status, ErrorResponseDTO(
                    status.value,
                    status.description,
                    errorCause
                )
            )
        }

        status(*HttpStatusCode.allStatusCodes.filter { it.value in 400..599 }.toTypedArray()) { call, status ->
            call.respond(
                status, ErrorResponseDTO(
                    status.value,
                    status.description,
                    statusToErrorCause(status)
                )
            )
        }
    }
}
