package cz.jeme.bacache.util

import com.auth0.jwk.JwkProviderBuilder
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.Claim
import java.net.URI
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.TimeUnit

private val jwkProvider = JwkProviderBuilder(URI("https://www.googleapis.com/oauth2/v3/certs").toURL())
    .cached(10, 24, TimeUnit.HOURS)
    .build()

fun verifyGoogleJwt(idToken: String, googleClientId: String): Map<String, Claim>? {
    val decoded = JWT.decode(idToken)
    val jwk = jwkProvider[decoded.keyId]
    val algorithm = Algorithm.RSA256(jwk.publicKey as RSAPublicKey, null)

    val verifier = JWT.require(algorithm)
        .withIssuer("https://accounts.google.com", "accounts.google.com")
        .withAudience(googleClientId)
        .acceptLeeway(300)
	.build()

    val verified = verifier.verify(idToken)
    return verified.claims
}   
