package cz.jeme.bacache.model.answer

import kotlin.time.Instant

interface BacacheTimetable {
    val bakalariOnline: Boolean?
    val earliestStart: BacacheDayTime?
    val latestEnd: BacacheDayTime?
    val dataTimestamp: Instant
    val days: List<BacacheDay>
}