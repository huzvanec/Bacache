package cz.jeme.bacache.service

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import com.auth0.jwt.interfaces.JWTVerifier
import io.ktor.server.config.*
import java.util.*
import kotlin.time.Duration
import kotlin.uuid.Uuid

class JwtService(config: ApplicationConfig) : Service {
    private val algo = Algorithm.HMAC256(config.property("auth.jwt.secret").getString())
    val issuer = config.property("auth.jwt.issuer").getString()
    val audience = config.property("auth.jwt.audience").getString()

    val verifier: JWTVerifier = JWT.require(algo)
        .withIssuer(issuer)
        .withAudience(audience)
        .build()

    fun createSessionToken(
        userUuid: Uuid,
        ttl: Duration
    ): String {
        return JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject(userUuid.toString())
            .withIssuedAt(Date())
            .withExpiresAt(Date(System.currentTimeMillis() + ttl.inWholeMilliseconds))
            .sign(algo)
    }

    fun verifySessionToken(token: String) = try {
        verifier.verify(token)
    } catch (_: JWTVerificationException) {
        null
    }
}