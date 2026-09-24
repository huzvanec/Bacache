package cz.jeme.bacache.model.answer.error.cause

import cz.jeme.bacache.model.answer.error.cause.details.EmptyErrorCauseDetails
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@ConsistentCopyVisibility
@Serializable
@SerialName("generic")
data class GenericErrorCause private constructor(
    override val message: String,
    override val details: EmptyErrorCauseDetails
) : ErrorCause() {
    constructor(name: String) : this(
        message = name,
        details = EmptyErrorCauseDetails
    )
}
