package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariRoom(
    @SerialName("Id")
    override val bakalariId: String,
    @SerialName("Abbrev")
    override val abbreviation: String?,
    @SerialName("Name")
    override val name: String?
) : NamedBakalariEntity {

    object Serializer : NamedIdCachingSerializer<BakalariRoom>(
        BakalariRoom::class,
        serializer(),
        { room, abbr, name -> room.copy(abbreviation = abbr, name = name) }
    ) {
        object List : IdCachingListSerializer()
    }
}