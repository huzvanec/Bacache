package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.KSerializer
import kotlin.reflect.KClass

abstract class BakalariIdCachingSerializer<T : NamedBakalariEntity>(
    clazz: KClass<T>,
    delegate: KSerializer<T>,
    private val copyWith: (T, String?, String?) -> T
) : IdCachingSerializer<BakalariId, T>(clazz, delegate) {
    override fun merge(existing: T, new: T): T? {
        if (conflicts(existing.abbreviation, new.abbreviation)) return null
        if (conflicts(existing.name, new.name)) return null
        return copyWith(
            existing,
            existing.abbreviation ?: new.abbreviation,
            existing.name ?: new.name
        )
    }

    private fun conflicts(a: String?, b: String?) = a != null && b != null && a != b
}