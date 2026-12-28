package android.util

/** Замена android.util.LruCache. */
open class LruCache<K : Any, V : Any>(private val maxSize: Int) {
    private val map = LinkedHashMap<K, V>()
    private var used = 0

    /** Вес записи; по умолчанию каждая весит 1. */
    protected open fun sizeOf(key: K, value: V): Int = 1

    @Synchronized fun get(key: K): V? = map.remove(key)?.also { map[key] = it }

    @Synchronized fun put(key: K, value: V): V? {
        val old = map.remove(key)
        map[key] = value
        if (old != null) used -= sizeOf(key, old)
        used += sizeOf(key, value)
        val it = map.entries.iterator()
        while (used > maxSize && it.hasNext()) {
            val e = it.next()
            used -= sizeOf(e.key, e.value)
            it.remove()
        }
        return old
    }

    @Synchronized fun remove(key: K): V? = map.remove(key)?.also { used -= sizeOf(key, it) }
    @Synchronized fun evictAll() { map.clear(); used = 0 }
}
