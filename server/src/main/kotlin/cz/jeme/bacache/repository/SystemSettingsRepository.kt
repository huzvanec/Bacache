package cz.jeme.bacache.repository

import cz.jeme.bacache.DatabaseRegistry
import cz.jeme.bacache.model.db.SystemSettingsTable
import io.ktor.server.application.*
import io.ktor.server.config.*
import org.jetbrains.exposed.v1.core.byteLiteral
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import kotlin.time.Duration

class SystemSettingsRepository(
    private val db: DatabaseRegistry,
    val env: ApplicationEnvironment
) : Repository {
    class DataType<T : Any> private constructor(
        val type: KType,
        private val deserializer: (String) -> T?,
        private val serializer: (T) -> String = { it.toString() }
    ) {
        companion object {
            private inline fun <reified T : Any> DataType(
                noinline deserializer: (String) -> T?,
                noinline serializer: (T) -> String = { it.toString() }
            ) = DataType(typeOf<T>(), deserializer, serializer)


            private val byType = hashMapOf<KType, DataType<out Any>>()

            fun <T : Any> ofType(type: KType): DataType<T> {
                val dataType = byType[type] ?: throw IllegalArgumentException(
                    "Could not find SystemSettings DataType for type: '${type}"
                )
                @Suppress("UNCHECKED_CAST")
                return dataType as DataType<T>
            }

            inline fun <reified T : Any> ofType() = ofType<T>(typeOf<T>())

            val STRING = DataType<String>(deserializer = { s -> s })
            val INT = DataType<Int>(deserializer = { s -> s.toIntOrNull() })
            val LONG = DataType<Long>(deserializer = { s -> s.toLongOrNull() })
            val BOOLEAN = DataType<Boolean>(deserializer = { s -> s.toBooleanStrictOrNull() })
            val DURATION = DataType<Duration>(
                deserializer = { s -> Duration.parseIsoString(s) },
                serializer = { d -> d.toIsoString() }
            )
        }

        init {
            byType[type] = this
        }

        fun deserialize(string: String?): T? = string?.let { deserializer(it) }
        fun serialize(value: T): String = serializer(value)
    }

    fun <T : Any> get(key: String, type: DataType<T>): T? {
        val value = db.transaction {
            SystemSettingsTable.select(SystemSettingsTable.value)
                .where { SystemSettingsTable.key eq key }
                .singleOrNull()?.get(SystemSettingsTable.value)
        }
        return type.deserialize(value)
    }

    inline fun <reified T : Any> get(key: String): T? = get(key, DataType.ofType<T>())

    fun exists(key: String) = db.transaction {
        SystemSettingsTable.select(byteLiteral(1))
            .where { SystemSettingsTable.key eq key }
            .empty()
            .not()
    }

    fun <T : Any> set(key: String, value: T, type: DataType<T>) = db.transaction {
        SystemSettingsTable.upsert(where = { SystemSettingsTable.key eq key }) {
            it[SystemSettingsTable.key] = key
            it[SystemSettingsTable.value] = type.serialize(value)
        }
    }

    inline fun <reified T : Any> set(key: String, value: T) = set(
        key,
        value,
        DataType.ofType<T>()
    )

    fun <T : Any> getOrPut(key: String, defaultValue: T, type: DataType<T>): T {
        return get(key, type) ?: set(key, defaultValue, type).let { defaultValue }
    }

    inline fun <reified T : Any> getOrPut(key: String, defaultValue: T): T = getOrPut(
        key, defaultValue,
        DataType.ofType<T>()
    )

    inline fun <reified T : Any> getOrFetch(key: String, applicationConfKey: String = key) =
        getOrPut<T>(key, env.config.property("settings.defaults.$applicationConfKey").getAs<T>())
}

