package cz.jeme.bacache.model.answer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BacacheLesson(
    val start: BacacheDayTime,
    val end: BacacheDayTime,
    @SerialName("is_last_room_lesson")
    val isLastRoomLesson: Boolean,
    val teacher: BacacheTeacher?,
    val room: BacacheRoom?,
    val subject: BacacheSubject?,
    val groups: List<BacacheGroup>,
    val cycles: List<String>
)