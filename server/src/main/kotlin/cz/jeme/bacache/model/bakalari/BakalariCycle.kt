package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BakalariCycle(
    @SerialName("Id")
    override val bakalariId: BakalariId,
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

    object Serializer : IdCachingSerializer<BakalariId, BakalariCycle>(BakalariCycle::class, serializer()) {
        override fun merge(existing: BakalariCycle, new: BakalariCycle): BakalariCycle? {
            if (existing.abbreviation != new.abbreviation) return null // abbrev je non-null
            if (existing.name != null && new.name != null && existing.name != new.name) return null

            return existing.copy(name = existing.name ?: new.name)
        }

        object List : IdCachingListSerializer()
    }

    companion object {
        private val cyclesByAbbrev = mutableMapOf<String, BakalariCycle>()
    }
}