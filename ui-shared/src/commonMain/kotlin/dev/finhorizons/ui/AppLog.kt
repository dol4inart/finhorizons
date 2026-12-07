package dev.finhorizons.ui

import kotlin.time.TimeSource

object AppLog {
    private const val MAX_LINES = 2000
    private val lines = ArrayDeque<String>()
    private val mark = TimeSource.Monotonic.markNow()

    /**
     * Платформа (MainActivity) подставляет сюда функцию записи строки в файловое хранилище.
     * Вызывается синхронно — реализация сама должна быть быстрой или перенаправлять в фон.
     */
    var persist: ((String) -> Unit)? = null

    fun add(line: String) {
        val t = mark.elapsedNow().inWholeMilliseconds
        val full = "[+$t ms] $line"
        lines.addLast(full)
        while (lines.size > MAX_LINES) lines.removeFirst()
        persist?.let {
            try {
                it(full)
            } catch (e: Throwable) {
                // never crash on logging
            }
        }
    }

    fun exception(context: String, e: Throwable) {
        add("$context: $e")
        val stack = e.stackTraceToString().lineSequence().take(24).toList()
        lines.addAll(stack.map { "    $it" })
        while (lines.size > MAX_LINES) lines.removeFirst()
        persist?.let { p -> stack.forEach { s -> try { p("    $s") } catch (_: Throwable) {} } }
    }

    fun size(): Int = lines.size

    fun dump(): String = lines.joinToString("\n")

    /** Строки из хранилища прошлых сессий (до 7 дней), подмешиваются при старте. */
    fun restore(persisted: List<String>) {
        persisted.reversed().forEach { full -> lines.addFirst(full) }
        while (lines.size > MAX_LINES) lines.removeFirst()
    }
}
