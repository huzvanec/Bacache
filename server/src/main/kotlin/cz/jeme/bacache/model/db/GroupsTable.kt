package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object GroupsTable : IntIdTable("groups") {
    val schoolId = reference(
        "school_id", SchoolsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val bakalariId = text("bakalari_id")

    val uuid = uuid("uuid").uniqueIndex()
    
    val classId = reference(
        "class_id",
        ClassesTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )
    
    val abbreviation = text("abbreviation").nullable()

    val name = text("name").nullable().default(null)

    init {
        uniqueIndex("uidx_groups_school_bakalari", schoolId, bakalariId)
    }
}
