package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariGroup(
    @SerialName("Id")
    override val bakalariId: String,
    @SerialName("Abbrev")
    override val abbreviation: String?,
    @SerialName("Name")
    override val name: String?,
    @SerialName("ClassId")
    val classBakalariId: String,
) : NamedBakalariEntity {
    object Serializer : IdCachingSerializer<String, BakalariGroup>(BakalariGroup::class, serializer()) {
        object List : IdCachingListSerializer()
    }
}