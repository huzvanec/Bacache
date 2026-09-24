package cz.jeme.bacache.model.answer.error.cause.details

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("with_reason")
data class ReasonedErrorCauseDetails(val reason: String) : ErrorCauseDetails