package cz.jeme.bacache.model.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.datetime.timestamp

object InvitationsTable : IntIdTable("invitations") {
    val token = text("token").uniqueIndex()
    val email = text("email")

    val createdAt = timestamp("created_at")
    val expiresAt = timestamp("expires_at")
    val usedAt = timestamp("used_at").nullable().default(null)
}