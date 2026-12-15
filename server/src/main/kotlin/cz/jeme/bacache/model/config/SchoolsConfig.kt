package cz.jeme.bacache.model.config

import kotlinx.serialization.Serializable

@Serializable
data class SchoolsConfig(
    val schools: List<SchoolConfig>
)