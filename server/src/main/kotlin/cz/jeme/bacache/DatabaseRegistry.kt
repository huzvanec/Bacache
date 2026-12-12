package cz.jeme.bacache

import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.sql.Connection

class DatabaseRegistry(
    val url: String,
    val driver: String,
    val user: String,
    private val password: String,
    val placeholders: Placeholders
) {
    companion object {
        private val logger = LoggerFactory.getLogger(DatabaseRegistry::class.java)
    }

    var initialized: Boolean = false
        private set

    val db by lazy {
        Database.connect(
            url = url,
            driver = driver,
            user = user,
            password = password
        ).also {
            transaction(it) {
                val meta = (connection.connection as Connection).metaData
                logger.info("Successfully connected to ${meta.userName}@${meta.url}")
                logger.info("Database: ${meta.databaseProductName} v${meta.databaseProductVersion}")
                logger.info("Driver: ${meta.driverName} v${meta.driverVersion}")
            }
        }
    }

    private val flyway by lazy {
        Flyway.configure()
            .dataSource(url, user, password)
            .placeholders(placeholders.toMap())
            .locations(
                "classpath:db/migration"
            )
            .load()
    }

    fun initialize() {
        require(!initialized) { "DatabaseRegistry already initialized" }
        flyway.migrate()
        initialized = true
    }

    fun <T> transaction(
        transactionIsolation: Int? = null,
        readOnly: Boolean? = null,
        statement: JdbcTransaction.() -> T
    ): T {
        require(initialized) { "DatabaseRegistry not initialized" }
        return transaction(db, transactionIsolation, readOnly, statement)
    }

    data class Placeholders(
        val legacySchoolName: String,
        val legacyBakalariUrl: String,
        val legacyBakalariFirstRefreshToken: String,
        val legacyBakalariClassIds: String
    ) {
        fun toMap() = mapOf(
            "legacySchoolName" to legacySchoolName,
            "legacyBakalariUrl" to legacyBakalariUrl,
            "legacyBakalariFirstRefreshToken" to legacyBakalariFirstRefreshToken,
            "legacyBakalariClassIds" to legacyBakalariClassIds
        )
    }
}