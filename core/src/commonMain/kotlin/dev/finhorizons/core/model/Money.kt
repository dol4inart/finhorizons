package dev.finhorizons.core.model

import kotlin.math.abs
import kotlin.math.round

object Money {
    fun fromRoubles(value: Double): Long = round(value * 100.0).toLong()

    fun toRoubles(kopecks: Long): Double = kopecks / 100.0

    fun formatRu(kopecks: Long): String {
        val sign = if (kopecks < 0) "-" else ""
        val a = abs(kopecks)
        return if (a % 100L == 0L) {
            sign + (a / 100L).toString()
        } else {
            sign + (a / 100L).toString() + "," + (a % 100L).toString().padStart(2, '0')
        }
    }

    fun parseRu(text: String): Long? {
        val t = text.trim()
            .replace(' ', ' ')
            .replace(" ", "")
            .replace("₽", "")
            .replace(" ", "")
            .trim()
        if (t.isEmpty()) return null
        val negative = t.startsWith("-")
        val body = t.removePrefix("-").removePrefix("+").replace(',', '.')
        val value = body.toDoubleOrNull() ?: return null
        val kopecks = round(value * 100.0).toLong()
        return if (negative) -kopecks else kopecks
    }
}
