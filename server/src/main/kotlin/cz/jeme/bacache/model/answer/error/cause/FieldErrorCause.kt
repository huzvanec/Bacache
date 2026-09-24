package cz.jeme.bacache.model.answer.error.cause

import cz.jeme.bacache.model.answer.error.cause.details.ReasonedErrorCauseDetails
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@ConsistentCopyVisibility
@Serializable
@SerialName("invalid_field")
data class FieldErrorCause private constructor(
    override val message: String,
    override val details: ReasonedErrorCauseDetails,
) : ErrorCause() {
    constructor(reason: String) : this(
        message = "One or more fields in your request are invalid.",
        details = ReasonedErrorCauseDetails(reason)
    )
}
