package cz.jeme.bacache.model.answer.error

import cz.jeme.bacache.model.answer.error.cause.ErrorCause
import kotlinx.serialization.Serializable

@Serializable
private data class ErrorContent(
    val code: Int,
    val description: String,
    val cause: ErrorCause
)

@ConsistentCopyVisibility
@Serializable
data class ErrorResponseDTO private constructor(
    private val error: ErrorContent
) {
    constructor(code: Int, name: String, cause: ErrorCause) : this(
        ErrorContent(code, name, cause)
    )
}
