package cz.jeme.bacache.model.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariConfig(
    val url: String,
    @SerialName("first_refresh_token")
    val firstRefreshToken: String,
    @SerialName("class_ids")
    val classIds: List<String>
)