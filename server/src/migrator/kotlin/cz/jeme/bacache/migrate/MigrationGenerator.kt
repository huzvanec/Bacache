@file:OptIn(ExperimentalDatabaseMigrationApi::class)

package cz.jeme.bacache.migrate

import cz.jeme.bacache.model.db.*
import org.jetbrains.exposed.v1.core.ExperimentalDatabaseMigrationApi
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import java.io.File

const val MIGRATION_NAME = "VX__generated"
val MIGRATIONS_DIRECTORY = File("src/main/resources/db/migration")
val TABLES = listOf(
    SystemSettingsTable,
    ClassesTable,
    GroupsTable,
    RoomsTable,
    TeachersTable,
    PermanentLessonsTable,
    SubjectsTable,
    ActualLessonsTable,
    PermanentLessonMultigroupsTable,
    ActualLessonMultigroupsTable,
    DaysTable,
    OAuthStateTable,
    InvitationsTable,
    UsersTable,
    ActualUpdatesTable,
    BakalariClientsTable,
    SchoolsTable,
    BakalariClassIdsTable,
    SchoolAccessTable
)

fun main(args: Array<String>) {
    val db = Database.connect(
        url = args[0],
        driver = "org.postgresql.Driver",
        user = args[1],
        password = args[2]
    )
    transaction(db) {
        MigrationUtils.generateMigrationScript(
            *TABLES.toTypedArray(),
            scriptDirectory = MIGRATIONS_DIRECTORY.absolutePath,
            scriptName = MIGRATION_NAME
        )
    }
}