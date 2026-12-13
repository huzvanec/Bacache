package cz.jeme.bacache.model.db

import cz.jeme.bacache.util.DayOfWeekUtil
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.datetime.time

object PermanentLessonsTable : IntIdTable("permanent_lessons") {
    val hourNumber = integer("hour_number")

    val schoolId = reference(
        "school_id", SchoolsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val classId = reference(
        "class_id", ClassesTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val subjectId = reference(
        "subject_id", SubjectsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val roomId = reference(
        "room_id", RoomsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val teacherId = reference(
        "teacher_id",
        TeachersTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val singleGroupId = reference(
        "single_group_id",
        GroupsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    ).nullable()

    val dayOfWeek = customEnumeration(
        name = "day_of_week",
        sql = "dayofweek",
        fromDb = DayOfWeekUtil.fromDb,
        toDb = DayOfWeekUtil.toDb
    )

    val startTime = time("start_time")
    val endTime = time("end_time")

    val cycles = array<String>("cycles")

    val isLastRoomLesson = bool("is_last_room_lesson")
}
