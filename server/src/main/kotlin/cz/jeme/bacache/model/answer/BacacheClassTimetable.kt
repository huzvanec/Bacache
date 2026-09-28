package cz.jeme.bacache.model.answer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class BacacheClassTimetable(
    @SerialName("bakalari_online")
    override val bakalariOnline: Boolean?,
    @SerialName("earliest_start")
    override val earliestStart: BacacheDayTime?,
    @SerialName("latest_end")
    override val latestEnd: BacacheDayTime?,
    @SerialName("data_timestamp")
    override val dataTimestamp: Instant,
    override val days: List<BacacheDay>,

    @SerialName("class")
    val studentClass: BacacheClass,
) : BacacheTimetable