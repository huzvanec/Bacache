@file:Suppress("NOTHING_TO_INLINE")

package cz.jeme.bacache.util

import java.util.concurrent.ConcurrentHashMap

typealias NullSafeConcurrentHashMap<K, V> = ConcurrentHashMap<K & Any, V & Any>

inline fun <K, V> concurrentHashMapOf() = NullSafeConcurrentHashMap<K, V>()

inline fun <K, V> concurrentHashMapOf(vararg pairs: Pair<K & Any, V & Any>) =
    NullSafeConcurrentHashMap<K, V>(pairs.size).apply { putAll(pairs) }