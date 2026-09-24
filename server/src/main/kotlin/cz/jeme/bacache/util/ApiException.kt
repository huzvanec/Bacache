package cz.jeme.bacache.util

import cz.jeme.bacache.model.answer.error.ErrorResponseDTO
import cz.jeme.bacache.model.answer.error.cause.ErrorCause
import io.ktor.http.*

class ApiException(val status: HttpStatusCode, val error: ErrorCause) : Exception() {
    fun toDTO() = ErrorResponseDTO(status.value, status.description, error)
}
