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
    object Serializer : NamedIdCachingSerializer<BakalariGroup>(
        BakalariGroup::class,
        serializer(),
        { group, abbr, name -> group.copy(abbreviation = abbr, name = name) }
    ) {
        object List : IdCachingListSerializer()
    }
}