package cz.jeme.bacache.model.answer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class BacacheTimetable(
    @SerialName("bakalari_online")
    val bakalariOnline: Boolean?,
    @SerialName("class")
    val studentClass: BacacheClass,
    @SerialName("earliest_start")
    val earliestStart: BacacheDayTime,
    @SerialName("latest_end")
    val latestEnd: BacacheDayTime,
    @SerialName("data_time_stamp")
    val dataTimeStamp: Instant,
    val days: List<BacacheDay>,
)