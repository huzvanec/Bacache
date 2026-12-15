package cz.jeme.bacache.model.config

import kotlinx.serialization.Serializable

@Serializable
data class SchoolConfig(
    val name: String,
    val bakalari: BakalariConfig,
    val legacy: Boolean = false
)