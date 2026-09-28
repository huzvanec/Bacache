package cz.jeme.bacache.model.answer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class BacacheClass(
    override val uuid: Uuid,
    override val abbreviation: String?,
    override val name: String?,
    @SerialName("class_teacher")
    val classTeacher: BacacheTeacher? = null
) : NamedBacacheEntity