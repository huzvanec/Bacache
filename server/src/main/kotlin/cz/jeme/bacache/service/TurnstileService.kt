package cz.jeme.bacache.service

import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.util.apiException
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.application.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

@Serializable
private data class TurnstileVerifyResponseDTO(
    @SerialName("success")
    val success: Boolean,
    @SerialName("challenge_ts")
    val challengeTimestamp: String? = null,
    @SerialName("hostname")
    val hostname: String? = null,
)

@Serializable
private data class TurnstileVerifyRequestDTO(
    @SerialName("secret")
    val secret: String,
    @SerialName("response")
    val clientToken: String,
    @SerialName("remoteip")
    val clientIp: String? = null,
    @SerialName("idempotency_key")
    val idempotencyKey: String? = null
)


const val VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify"

class TurnstileService(env: ApplicationEnvironment, private val client: HttpClient) : Service {
    private val secret: String = env.config.property("turnstile.secret").getString()

    @OptIn(ExperimentalContracts::class)
    suspend fun verifyToken(token: String?, clientIp: String? = null): Boolean {
        contract {
            returns(true) implies (token != null)
        }
        if (token == null) return false

        val response = client.post(VERIFY_URL) {
            contentType(ContentType.Application.Json)
            setBody(
                TurnstileVerifyRequestDTO(
                    secret = secret,
                    clientToken = token,
                    clientIp = clientIp
                )
            )
        }.body<TurnstileVerifyResponseDTO>()
        return response.success
    }

    suspend fun verifyTokenOrThrow(token: String?, clientIp: String? = null): String {
        verifyToken(token, clientIp) || apiException(
            HttpStatusCode.UnprocessableEntity,
            FieldErrorCause(reason = "Human verification failed.")
        )
        return token
    }
}
