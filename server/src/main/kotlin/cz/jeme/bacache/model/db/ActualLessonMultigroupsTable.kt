package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object ActualLessonMultigroupsTable : IntIdTable("actual_lesson_multigroups") {
    val groupId = reference(
        "group_id",
        GroupsTable,
        onDelete = ReferenceOption.CASCADE,
        onUpdate = ReferenceOption.CASCADE
    )

    val actualLessonId = reference(
        "actual_lesson_id",
        ActualLessonsTable,
        onDelete = ReferenceOption.CASCADE,
        onUpdate = ReferenceOption.CASCADE
    )
}