package dev.finhorizons.core.finance

import kotlinx.datetime.LocalDate

object RuFormats {
    private val dayNames = listOf(
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
    )

    private val monthNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
    )

    fun formatDate(date: LocalDate): String =
        date.dayOfMonth.toString().padStart(2, '0') + "." +
            date.monthNumber.toString().padStart(2, '0') + "." +
            date.year.toString().padStart(4, '0')

    fun parseDate(text: String): LocalDate? {
        val t = text.trim()
        return try {
            when {
                t.contains('.') -> {
                    val parts = t.split('.')
                    if (parts.size != 3) return null
                    LocalDate(parts[2].toInt(), parts[1].toInt(), parts[0].toInt())
                }
                t.contains('-') -> LocalDate.parse(t)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun dayName(date: LocalDate): String = dayNames[date.dayOfWeek.ordinal]

    fun monthLabel(date: LocalDate): String = monthNames[date.monthNumber - 1] + " " + date.year

    fun monthKey(date: LocalDate): String =
        date.year.toString().padStart(4, '0') + "-" + date.monthNumber.toString().padStart(2, '0')
}
