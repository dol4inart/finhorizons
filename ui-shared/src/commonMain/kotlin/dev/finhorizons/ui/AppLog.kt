package dev.finhorizons.ui

import kotlin.time.TimeSource

object AppLog {
    private const val MAX_LINES = 1000
    private val lines = ArrayDeque<String>()
    private val mark = TimeSource.Monotonic.markNow()

    fun add(line: String) {
        val t = mark.elapsedNow().inWholeMilliseconds
        lines.addLast("[+$t ms] $line")
        while (lines.size > MAX_LINES) lines.removeFirst()
    }

    fun size(): Int = lines.size

    fun dump(): String = lines.joinToString("\n")
}
