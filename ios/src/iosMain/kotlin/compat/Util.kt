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
