package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.datetime.timestamp

object OAuthStateTable : Table("oauth_state") {
    val state = text("state")
    val invitationId = reference(
        "invitation_id",
        InvitationsTable,
        onUpdate = ReferenceOption.CASCADE,
        onDelete = ReferenceOption.CASCADE
    ).uniqueIndex()
    val createdAt = timestamp("created_at")

    override val primaryKey = PrimaryKey(state)
}