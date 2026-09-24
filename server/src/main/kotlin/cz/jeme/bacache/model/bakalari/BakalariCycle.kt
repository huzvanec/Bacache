package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariCycle(
    @SerialName("Id")
    override val bakalariId: String,
    @SerialName("Abbrev")
    override val abbreviation: String,
    @SerialName("Name")
    override val name: String?
) : NamedBakalariEntity {
    init {
//        if (cyclesByAbbrev.containsKey(abbreviation)) {
//            throw IllegalArgumentException("Cycle with abbreviation $abbreviation already exists. This is probably a bug in IdCachingSerializer.")
//        }
        cyclesByAbbrev[abbreviation] = this
    }

    object Serializer : IdCachingSerializer<String, BakalariCycle>(BakalariCycle::class, serializer()) {
        object List : IdCachingListSerializer()
    }

    companion object {
        private val cyclesByAbbrev = mutableMapOf<String, BakalariCycle>()
    }
}