package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariTeacher(
    @SerialName("Id")
    override val bakalariId: BakalariId,
    @SerialName("Abbrev")
    override val abbreviation: String?,
    @SerialName("Name")
    override val name: String?
) : NamedBakalariEntity {
    object Serializer : BakalariIdCachingSerializer<BakalariTeacher>(
        BakalariTeacher::class,
        serializer(),
        { teacher, abbr, name -> teacher.copy(abbreviation = abbr, name = name) }
    ) {
        object List : IdCachingListSerializer()
    }
}