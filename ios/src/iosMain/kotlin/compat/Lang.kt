package ios.compat

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

// То, что общий код берёт из JVM без импорта.

object Math {
    fun round(x: Float): Int = kotlin.math.floor(x + 0.5f).toInt()
    fun round(x: Double): Long = kotlin.math.floor(x + 0.5).toLong()
    const val PI: Double = kotlin.math.PI
    fun toRadians(d: Double): Double = d * kotlin.math.PI / 180.0
    fun toDegrees(r: Double): Double = r * 180.0 / kotlin.math.PI
    fun sin(x: Double) = kotlin.math.sin(x)
    fun cos(x: Double) = kotlin.math.cos(x)
    fun pow(a: Double, b: Double) = a.pow(b)
    fun signum(x: Double) = kotlin.math.sign(x)
    fun signum(x: Float) = kotlin.math.sign(x)
    fun abs(x: Float) = kotlin.math.abs(x)
    fun max(a: Float, b: Float) = kotlin.math.max(a, b)
    fun min(a: Float, b: Float) = kotlin.math.min(a, b)
}

object System {
    fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()
    fun nanoTime(): Long = currentTimeMillis() * 1_000_000
}

/** Всё рисование и разбор идут на главном потоке, поэтому блокировки не нужны. */
inline fun <T> synchronized(lock: Any, block: () -> T): T = block()

@Target(AnnotationTarget.FUNCTION)
annotation class Synchronized

/** Фоновая работа выполняется сразу: распаковка значков занимает секунды и только при первом запуске. */
class Thread(private val body: () -> Unit, name: String = "") {
    fun start() = body()
}

object Charsets {
    object UTF_8
}

fun ByteArray.toString(charset: Charsets.UTF_8): String = decodeToString()
fun String.toByteArray(charset: Charsets.UTF_8): ByteArray = encodeToByteArray()

fun <K : Comparable<K>, V> Map<K, V>.toSortedMap(): Map<K, V> = entries.sortedBy { it.key }.associate { it.key to it.value }

fun <K, V> MutableMap<K, V>.putIfAbsent(key: K, value: V): V? {
    val old = this[key]
    if (old == null) this[key] = value
    return old
}

fun <K, V> Map<K, V>.getOrDefault(key: K, default: V): V = this[key] ?: default

/** Словарь с вытеснением давно не использованных записей. */
class BoundedMap<K, V>(private val max: Int) {
    private val map = LinkedHashMap<K, V>()

    operator fun get(key: K): V? = map.remove(key)?.also { map[key] = it }

    operator fun set(key: K, value: V) {
        map.remove(key)
        map[key] = value
        while (map.size > max) map.remove(map.keys.first())
    }

    fun clear() = map.clear()
}

private val spec = Regex("%(0?)(\\d*)(?:\\.(\\d+))?([dfsxX%])")

private fun fixed(v: Double, digits: Int): String {
    if (v.isNaN()) return "NaN"
    if (v.isInfinite()) return if (v > 0) "Infinity" else "-Infinity"
    val scale = 10.0.pow(digits)
    val n = round(abs(v) * scale).toLong()
    val s = n.toString().padStart(digits + 1, '0')
    val body = if (digits == 0) s else s.dropLast(digits) + "." + s.takeLast(digits)
    return if (v < 0 && n != 0L) "-$body" else body
}

private fun formatted(pattern: String, args: Array<out Any?>): String {
    var i = 0
    return spec.replace(pattern) { m ->
        val (zero, width, precision, type) = m.destructured
        val out = when (type) {
            "%" -> "%"
            "f" -> fixed((args[i++] as Number).toDouble(), precision.toIntOrNull() ?: 6)
            "d" -> (args[i++] as Number).toLong().toString()
            "x" -> (args[i++] as Number).toInt().toUInt().toString(16)
            "X" -> (args[i++] as Number).toInt().toUInt().toString(16).uppercase()
            else -> args[i++].toString()
        }
        out.padStart(width.toIntOrNull() ?: 0, if (zero == "0") '0' else ' ')
    }
}

fun String.format(vararg args: Any?): String = formatted(this, args)
fun String.format(locale: Locale, vararg args: Any?): String = formatted(this, args)
fun String.Companion.format(pattern: String, vararg args: Any?): String = formatted(pattern, args)
fun String.Companion.format(locale: Locale, pattern: String, vararg args: Any?): String = formatted(pattern, args)

fun <K> MutableMap<K, Int>.merge(key: K, value: Int, combine: (Int, Int) -> Int): Int {
    val old = this[key]
    val next = if (old == null) value else combine(old, value)
    this[key] = next
    return next
}

/** Рисование идёт в одном потоке, поэтому хватает одного экземпляра. */
class ThreadLocal<T>(private val create: () -> T) {
    private val value: T by lazy(create)
    fun get(): T = value

    companion object {
        fun <T> withInitial(create: () -> T) = ThreadLocal(create)
    }
}

fun String.lowercase(locale: Locale): String = lowercase()
fun String.uppercase(locale: Locale): String = uppercase()
