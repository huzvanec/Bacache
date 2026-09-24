package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object UsersTable : IntIdTable("users") {
    val uuid = uuid("uuid").uniqueIndex()
    val googleSub = text("google_sub").uniqueIndex()
    val email = text("email").uniqueIndex()
    val invitationId = reference(
        "invitation_id",
        InvitationsTable,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.RESTRICT
    ).nullable()
    val name = text("name")
    val pictureUrl = text("picture_url").nullable().default(null)
    val abbreviation = text("abbreviation").uniqueIndex().nullable().default(null)
}