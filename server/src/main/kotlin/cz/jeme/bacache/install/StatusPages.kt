package cz.jeme.bacache.install

import cz.jeme.bacache.model.answer.error.ErrorResponseDTO
import cz.jeme.bacache.model.answer.error.cause.GenericErrorCause
import cz.jeme.bacache.util.ApiException
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import org.slf4j.LoggerFactory
import java.lang.invoke.MethodHandles

private val clientErrorCause = GenericErrorCause("The request is malformed or incorrectly formatted.")
private val serverErrorCause = GenericErrorCause("Internal server error occurred.")
private val logger = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass())

private fun statusToErrorCause(status: HttpStatusCode) = when (status.value) {
    in 400..499 -> clientErrorCause
    else -> serverErrorCause
}

private fun errorResponse(status: HttpStatusCode) = ErrorResponseDTO(
    status.value,
    status.description,
    statusToErrorCause(status)
)

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(cause.status, cause.toDTO())
        }

        exception<Throwable> { call, caught ->
            val status = defaultExceptionStatusCode(caught) ?: HttpStatusCode.InternalServerError
            if (statusToErrorCause(status) === serverErrorCause) {
                // not in range 400..499, log the exception
                logger.error("An exception occurred:", caught)
            }
            call.respond(status, errorResponse(status))
        }

        status(*HttpStatusCode.allStatusCodes.filter { it.value in 400..599 }.toTypedArray()) { call, status ->
            call.respond(status, errorResponse(status))
        }
    }
}