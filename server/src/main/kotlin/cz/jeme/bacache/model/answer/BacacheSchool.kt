package cz.jeme.bacache.model.answer

import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class BacacheSchool(
    val uuid: Uuid,
    val name: String
)