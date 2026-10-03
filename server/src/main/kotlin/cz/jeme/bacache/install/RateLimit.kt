package cz.jeme.bacache.install

import cz.jeme.bacache.util.ip
import io.ktor.server.application.*
import io.ktor.server.plugins.ratelimit.*
import kotlin.time.Duration.Companion.seconds

fun Application.configureRateLimit() {
    install(RateLimit) {
        global {
            // limit requests per second per IP
            rateLimiter(limit = 20, refillPeriod = 1.seconds)
            requestKeyIp()
        }
    }
}

private fun RateLimitProviderConfig.requestKeyIp() = requestKey { call -> call.request.ip }
 