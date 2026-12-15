package cz.jeme.bacache.service

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.db.InvitationsTable
import org.jetbrains.exposed.v1.jdbc.insert
import java.security.SecureRandom
import kotlin.random.asKotlinRandom
import kotlin.time.Clock
import kotlin.time.Duration

private const val INVITE_CODE_LENGTH = 16

class InviteService(private val db: DatabaseRegistry) : Service {
    private val secureRandom = SecureRandom().asKotlinRandom()

    fun generateInviteToken(email: String, schoolId: Int, ttl: Duration): String {
        val tokenBytes = secureRandom.nextBytes(INVITE_CODE_LENGTH)
        val token = tokenBytes.joinToString("") { "%02x".format(it) }

        db.transaction {
            InvitationsTable.insert {
                it[this.token] = token
                it[this.email] = email
                it[this.schoolId] = schoolId
                it[this.createdAt] = Clock.System.now()
                it[this.expiresAt] = Clock.System.now() + ttl
            }
        }

        // TODO send emails?

        return token
    }
}