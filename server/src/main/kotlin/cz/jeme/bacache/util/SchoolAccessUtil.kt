package cz.jeme.bacache.util

import cz.jeme.bacache.model.db.SchoolAccessTable
import cz.jeme.bacache.model.db.UsersTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import kotlin.uuid.Uuid

context(_: JdbcTransaction)
fun hasSchoolAccess(userUuid: Uuid, schoolId: EntityID<Int>): Boolean {
    return SchoolAccessTable.join(
        UsersTable,
        JoinType.INNER,
        SchoolAccessTable.userId,
        UsersTable.id
    ).select(SchoolAccessTable.id).where {
        (SchoolAccessTable.schoolId eq schoolId) and (UsersTable.uuid eq userUuid)
    }.limit(1).any()
}
