package cz.jeme.bacache.service

import cz.jeme.bacache.repository.SystemSettingsRepository
import io.ktor.server.application.*
import io.ktor.server.config.*
import kotlin.reflect.KProperty
import kotlin.time.Duration

class SystemSettingsService(
    env: ApplicationEnvironment,
    val repo: SystemSettingsRepository
) : Service {
    private val entryTtlMinutes = env.config.property("settings.cache_ttl_minutes").getAs<Int>()
    private val entryTtlMillis = entryTtlMinutes * 60 * 1000

    inner class SystemSettingEntry<T>(private val initialize: () -> T) {
        @Volatile
        private var value: T? = null

        @Volatile
        private var lastFetchTime: Long = -1

        fun isDirty() = value == null || System.currentTimeMillis() - lastFetchTime > entryTtlMillis

        fun markDirty() {
            value = null
            lastFetchTime = -1
        }

        @Synchronized
        fun forceFetch(): T {
            value = initialize()
            lastFetchTime = System.currentTimeMillis()
            return value!!
        }

        operator fun getValue(thisRef: Any?, property: KProperty<*>): T {
            if (isDirty()) {
                synchronized(this) {
                    if (isDirty()) {
                        value = initialize()
                        lastFetchTime = System.currentTimeMillis()
                    }
                }
            }
            return value!!
        }
    }

    private val entries = mutableSetOf<SystemSettingEntry<*>>()

    private fun <T> entry(initialize: () -> T): SystemSettingEntry<T> {
        val entry = SystemSettingEntry(initialize)
        entries += entry
        return entry
    }

    fun markDirtyAll() {
        entries.forEach(SystemSettingEntry<*>::markDirty)
    }

    fun forceFetchAll() {
        entries.forEach(SystemSettingEntry<*>::forceFetch)
    }

    // === SETTINGS ===

    val baseUrl by entry { repo.getOrFetch<String>("base_url") }
    val bakalariBaseUrl by entry { repo.getOrFetch<String>("bakalari_base_url") }
    val bakalariRefreshToken by entry { repo.getOrFetch<String>("bakalari_refresh_token") }
    val bakalariClassIds by entry { repo.getOrFetch<String>("bakalari_class_ids").split(',') }
    val pendingLoginTtl by entry { repo.getOrFetch<Duration>("pending_login_ttl") }
    val invitationTokenTtl by entry { repo.getOrFetch<Duration>("invitation_token_ttl") }
    val sessionTokenTtl by entry { repo.getOrFetch<Duration>("session_token_ttl") }
    val postAuthUrl by entry { repo.getOrFetch<String>("post_auth_url") }
    val actualTimetableTtl by entry { repo.getOrFetch<Duration>("actual_timetable_ttl") }
    val teacherActualTimetableTtl by entry { repo.getOrFetch<Duration>("teacher_actual_timetable_ttl") }
}
