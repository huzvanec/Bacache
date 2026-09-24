package cz.jeme.bacache.routing

import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
@ConsistentCopyVisibility
data class PingDTO private constructor(
    val status: String,
    val timestamp: Long
) {
    // second constructor forces timestamp to the object creation time
    constructor(status: String) : this(status, System.currentTimeMillis())
}

fun Routing.rootRoutes() {
    get("/") {
        call.respond(PingDTO(status = "ok"))
    }

    authenticate("session-jwt") {
        get("/auth/test") {
            call.respond(PingDTO(status = "authenticated"))
        }
    }
}
