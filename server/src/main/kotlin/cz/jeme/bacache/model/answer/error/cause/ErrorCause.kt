package cz.jeme.bacache.model.answer.error.cause

import cz.jeme.bacache.model.answer.error.cause.details.ErrorCauseDetails
import kotlinx.serialization.Serializable

@Serializable
sealed class ErrorCause {
    abstract val message: String
    abstract val details: ErrorCauseDetails

}
