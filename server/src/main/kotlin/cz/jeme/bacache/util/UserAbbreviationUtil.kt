package cz.jeme.bacache.util

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.db.UsersTable
import org.jetbrains.exposed.v1.core.byteLiteral
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.uuid.Uuid

private fun isVowel(char: Char) = char in "aeiouy"

object UserAbbreviationUtil {
    fun generateUniqueAndUpdate(db: DatabaseRegistry, userUuid: Uuid, userName: String?): String {
        val name: String = userName ?: db.transaction {
            UsersTable.select(UsersTable.name)
                .where { UsersTable.uuid eq userUuid }
                .firstOrNull() ?: throw IllegalArgumentException("User '$userUuid' does not exist")
        }[UsersTable.name]
        val abbreviation = generateUnique(db, name)

        db.transaction {
            UsersTable.update(where = { UsersTable.uuid eq userUuid }) {
                it[UsersTable.abbreviation] = abbreviation
            }
        }

        return abbreviation
    }

    fun generateUnique(db: DatabaseRegistry, userName: String): String {
        val parts = userName.lowercase().split(' ')
        val lastName = parts.last().replaceFirstChar { it.titlecase() }
        val firstNames = parts.dropLast(1).joinToString("")

        fun testExists(newAbbr: String) = db.transaction {
            UsersTable.select(byteLiteral(1))
                .where { UsersTable.abbreviation eq newAbbr }
                .empty()
                .not()
        }

        var letterCount = 3
        while (true) {
            val source: String? = if (lastName.length >= letterCount) {
                // příjmení stačí na počet znaků
                lastName
            } else if (lastName.length + firstNames.length >= letterCount) {
                // příjmení už samotné nestačí, přidej k němu ostatní jména uživatele
                lastName + firstNames
            } else {
                // ani příjmení se jmény už nestačí
                null
            }

            if (source == null) {
                // ani příjmení se jmény nestačilo, začni číslovat
                val allNames = lastName + firstNames
                var endNumber = 1
                while (true) {
                    val newAbbr = allNames + endNumber.toString()
                    if (testExists(newAbbr)) {
                        endNumber++
                        continue
                    }
                    return newAbbr
                }
            }

            val abbr = source.substring(0, letterCount)
            if (testExists(abbr)) {
                letterCount++
                continue
            }

            return abbr
        }
    }
}