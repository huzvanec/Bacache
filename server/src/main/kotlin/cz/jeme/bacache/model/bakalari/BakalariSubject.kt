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
    object Serializer : NamedIdCachingSerializer<BakalariSubject>(
        BakalariSubject::class, serializer(),
        { subject, abbr, name -> subject.copy(abbreviation = abbr, name = name) }
    ) {
        object List : IdCachingListSerializer()
    }
}