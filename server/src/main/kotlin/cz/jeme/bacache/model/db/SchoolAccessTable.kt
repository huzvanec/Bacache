package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object SchoolAccessTable : IntIdTable("school_access") {
    val schoolId = reference(
        "school_id",
        SchoolsTable.id,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.RESTRICT
    )
    val userId = reference(
        "user_id",
        UsersTable.id,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.RESTRICT
    )

    init {
        uniqueIndex("uidx_school_user", schoolId, userId)
    }
}