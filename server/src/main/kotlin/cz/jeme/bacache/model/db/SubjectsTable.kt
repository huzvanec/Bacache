package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object SubjectsTable : IntIdTable("subjects") {
    val schoolId = reference(
        "school_id", SchoolsTable,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.CASCADE
    )

    val bakalariId = text("bakalari_id")

    val uuid = uuid("uuid").uniqueIndex()
    
    val abbreviation = text("abbreviation").nullable()

    val name = text("name").nullable().default(null)

    init {
        uniqueIndex("uidx_subjects_school_bakalari", schoolId, bakalariId)
    }
}
