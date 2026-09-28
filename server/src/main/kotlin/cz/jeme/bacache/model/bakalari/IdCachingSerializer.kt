package cz.jeme.bacache.model.bakalari

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.reflect.KClass

//private val logger = LoggerFactory.getLogger(IdCachingSerializer::class.java)

object IdCachingRegistry {
    val registries = hashMapOf<KClass<*>, MutableMap<*, out BakalariKeyed<*>>>()

    inline operator fun <K : Any, reified T : BakalariKeyed<K>> get(key: K): T? = get(T::class, key)

    fun <K : Any, T : BakalariKeyed<K>> get(clazz: KClass<T>, key: K): T? {
        @Suppress("UNCHECKED_CAST")
        val registry = registries.getOrPut(clazz) { mutableMapOf<K, T>() } as MutableMap<K, T>
        return registry[key]
    }

    inline operator fun <K : Any, reified T : BakalariKeyed<K>> set(key: K, value: T) = set(T::class, key, value)

    fun <K : Any, T : BakalariKeyed<K>> set(clazz: KClass<T>, key: K, value: T) {
        @Suppress("UNCHECKED_CAST")
        val registry = registries.getOrPut(clazz) { mutableMapOf<K, T>() } as MutableMap<K, T>
        registry[key] = value
    }

    fun flush(registry: KClass<*>) {
        registries.remove(registry)
    }

    fun flushAll() {
        registries.clear()
    }
}

abstract class IdCachingSerializer<K : Any, T : BakalariKeyed<K>>(
    private val clazz: KClass<T>,
    private val delegate: KSerializer<T>,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = delegate.descriptor

    /**
     * Sloučí dvě verze téže entity. Vrátí null, pokud jsou neslučitelné.
     */
    protected abstract fun merge(existing: T, new: T): T?

    override fun deserialize(decoder: Decoder): T {
        val entity = delegate.deserialize(decoder)
        val existingEntity = IdCachingRegistry.get(clazz, entity.bakalariId)
        if (existingEntity == null) {
            IdCachingRegistry.set(clazz, entity.bakalariId, entity)
            return entity
        }
        if (entity == existingEntity) return existingEntity

        val merged = merge(existingEntity, entity) ?: throw SerializationException(
            """Two different entities (of type '${entity.javaClass.simpleName}') share ID '${entity.bakalariId}'
                |First: $existingEntity
                |Second: $entity""".trimMargin()
        )

        IdCachingRegistry.set(clazz, entity.bakalariId, merged)
        return merged
    }

    override fun serialize(encoder: Encoder, value: T) = delegate.serialize(encoder, value)

    abstract inner class IdCachingListSerializer : KSerializer<List<T>> by ListSerializer(this@IdCachingSerializer)
}