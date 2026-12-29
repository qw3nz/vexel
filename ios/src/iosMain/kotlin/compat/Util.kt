package java.util

import platform.Foundation.NSLocale
import platform.Foundation.NSUUID
import platform.Foundation.preferredLanguages

class Locale(val language: String) {
    companion object {
        val US = Locale("en")
        fun getDefault(): Locale = Locale((NSLocale.preferredLanguages.firstOrNull() as? String)?.substringBefore('-') ?: "en")
    }
}

class UUID private constructor(private val text: String) {
    override fun toString() = text

    companion object {
        fun randomUUID() = UUID(NSUUID().UUIDString.lowercase())
    }
}

object Calendar {
    const val DAY_OF_MONTH = 5
    const val DAY_OF_WEEK = 7
}

/** Только то, что нужно сетке календаря: месяц с нуля, дни недели с воскресенья = 1. */
class GregorianCalendar(private val year: Int, private val month: Int, private val day: Int) {
    private fun leap() = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    fun getActualMaximum(field: Int): Int = when (month) {
        1 -> if (leap()) 29 else 28
        3, 5, 8, 10 -> 30
        else -> 31
    }

    fun get(field: Int): Int {
        val shift = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        val y = if (month < 2) year - 1 else year
        return (y + y / 4 - y / 100 + y / 400 + shift[month] + day) % 7 + 1
    }
}

/** Тот же генератор, что в java.util.Random: одно зерно даёт те же числа, что на Android. */
class Random(seed: Long) {
    private var state = (seed xor 0x5DEECE66DL) and MASK

    private fun next(bits: Int): Int {
        state = (state * 0x5DEECE66DL + 0xBL) and MASK
        return (state ushr (48 - bits)).toInt()
    }

    fun nextFloat(): Float = next(24) / (1 shl 24).toFloat()
    fun nextDouble(): Double = ((next(26).toLong() shl 27) + next(27)) * (1.0 / (1L shl 53))
    fun nextBoolean(): Boolean = next(1) != 0
    fun nextInt(): Int = next(32)

    fun nextInt(bound: Int): Int {
        require(bound > 0)
        if (bound and -bound == bound) return ((bound * next(31).toLong()) shr 31).toInt()
        var bits: Int
        var value: Int
        do {
            bits = next(31)
            value = bits % bound
        } while (bits - value + (bound - 1) < 0)
        return value
    }

    private companion object { const val MASK = (1L shl 48) - 1 }
}
