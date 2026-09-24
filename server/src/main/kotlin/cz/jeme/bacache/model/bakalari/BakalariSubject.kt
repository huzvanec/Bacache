package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariSubject(
    @SerialName("Id")
    override val bakalariId: String,
    @SerialName("Abbrev")
    override val abbreviation: String?,
    @SerialName("Name")
    override val name: String?
) : NamedBakalariEntity {
    object Serializer : IdCachingSerializer<String, BakalariSubject>(BakalariSubject::class, serializer()) {
        object List : IdCachingListSerializer()
    }
}