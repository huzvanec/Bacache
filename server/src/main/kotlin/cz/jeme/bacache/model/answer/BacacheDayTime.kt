package cz.jeme.bacache.model.answer

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

@ConsistentCopyVisibility
@Serializable
data class BacacheDayTime private constructor(
    val time: LocalTime,
    val seconds: Int
) : Comparable<BacacheDayTime> {
    override fun compareTo(other: BacacheDayTime): Int = seconds.compareTo(other.seconds)

    companion object {
        val cache = Int2ObjectOpenHashMap<BacacheDayTime>()

        fun of(time: LocalTime): BacacheDayTime {
            val seconds = time.toSecondOfDay()
            return cache.computeIfAbsent(seconds) {
                BacacheDayTime(
                    time,
                    seconds
                )
            }
        }
    }
}