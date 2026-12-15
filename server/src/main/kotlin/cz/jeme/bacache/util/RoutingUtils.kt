package cz.jeme.bacache.util

import cz.jeme.bacache.model.answer.error.cause.ErrorCause
import cz.jeme.bacache.model.answer.error.cause.FieldErrorCause
import cz.jeme.bacache.model.answer.error.cause.GenericErrorCause
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.plugins.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import kotlinx.datetime.LocalDate
import kotlin.uuid.Uuid

fun apiException(code: HttpStatusCode, error: ErrorCause): Nothing {
    throw ApiException(code, error)
}

fun apiException(code: HttpStatusCode, message: String): Nothing {
    throw ApiException(code, GenericErrorCause(message))
}

val ApplicationRequest.ip get() = origin.remoteAddress

fun RoutingContext.parseUuidOrThrow(paramName: String = "uuid"): Uuid {
    val uuidStr = call.parameters[paramName]
    return Uuid.parseOrNull(uuidStr ?: "") ?: apiException(
        HttpStatusCode.UnprocessableEntity,
        FieldErrorCause("Invalid UUID format")
    )
}

fun RoutingContext.parseDateOrThrow(paramName: String = "date"): LocalDate {
    val dateStr = call.parameters[paramName]
    return try {
        LocalDate.parse(dateStr ?: "", LocalDate.Formats.ISO)
    } catch (_: IllegalArgumentException) {
        apiException(
            HttpStatusCode.UnprocessableEntity,
            FieldErrorCause("Invalid date format")
        )
    }
}


fun RoutingContext.requireUserAuthUuid(): Uuid {
    val principal = call.principal<JWTPrincipal>() ?: apiException(
        HttpStatusCode.Unauthorized,
        "JWT principal not present"
    )
    return Uuid.parseOrNull(principal.payload.subject) ?: apiException(
        HttpStatusCode.Unauthorized,
        "JWT invalid"
    )
}