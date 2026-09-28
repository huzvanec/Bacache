package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.time.Duration.Companion.minutes

@Serializable
data class BakalariHour(
    @SerialName("Id")
    override val bakalariId: Int,
    @SerialName("Start")
    val minutesFromMidnight: Int,
    @SerialName("Duration")
    val durationMinutes: Int
) : BakalariKeyed<Int> {
    @Transient
    val duration = durationMinutes.minutes

    object Serializer : IdCachingSerializer<Int, BakalariHour>(
        BakalariHour::class,
        serializer()
    ) {
        // žádná nullable pole
        override fun merge(existing: BakalariHour, new: BakalariHour): BakalariHour? = null

        object List : IdCachingListSerializer()
    }
}