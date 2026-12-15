package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariGroup(
    @SerialName("Id")
    override val bakalariId: BakalariId,
    @SerialName("Abbrev")
    override val abbreviation: String?,
    @SerialName("Name")
    override val name: String?,
    @SerialName("ClassId")
    val classbakalariId: BakalariId,
) : NamedBakalariEntity {
    object Serializer : BakalariIdCachingSerializer<BakalariGroup>(
        BakalariGroup::class,
        serializer(),
        { group, abbr, name -> group.copy(abbreviation = abbr, name = name) }
    ) {
        object List : IdCachingListSerializer()
    }
}