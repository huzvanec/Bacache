package cz.jeme.bacache.model.answer

import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class BacacheSubject(
    override val uuid: Uuid,
    override val abbreviation: String?,
    override val name: String?
) : NamedBacacheEntity