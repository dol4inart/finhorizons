package dev.finhorizons

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Файловое хранилище логов: один файл на день (app-ГГГГ-ММ-ДД.log), ротация 7 дней.
 * Краши пишутся отдельными файлами crash-*.txt и подмешиваются в лог следующего старта.
 */
object LogStore {
    private const val KEEP_DAYS = 7
    private val io = Executors.newSingleThreadExecutor()
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun dir(context: Context): File = File(context.filesDir, "logs").apply { mkdirs() }

    fun install(context: Context) {
        dev.finhorizons.ui.AppLog.persist = { line -> io.execute { append(context, line) } }
        // restore recent persisted lines + last crash
        val persisted = readRecent(context)
        if (persisted.isNotEmpty()) {
            dev.finhorizons.ui.AppLog.restore(persisted.takeLast(400))
        }
        readLastCrash(context)?.let { crash ->
            dev.finhorizons.ui.AppLog.add("PREVIOUS CRASH (see file): ${crash.take(600)}")
        }
        prune(context)
    }

    private fun append(context: Context, line: String) {
        try {
            val f = File(dir(context), "app-${dayFormat.format(Date())}.log")
            f.appendText(line + "\n")
        } catch (e: Throwable) {
        }
    }

    private fun readRecent(context: Context): List<String> {
        val files = dir(context).listFiles { f -> f.name.startsWith("app-") }?.sortedBy { it.name } ?: return emptyList()
        return files.takeLast(2).flatMap { f -> runCatching { f.readLines().takeLast(200) }.getOrDefault(emptyList()) }
    }

    private fun prune(context: Context) {
        val cutoff = System.currentTimeMillis() - KEEP_DAYS * 24L * 3600 * 1000
        dir(context).listFiles()?.forEach { f ->
            val name = f.name
            when {
                name.startsWith("app-") -> {
                    val date = runCatching {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(name.removePrefix("app-").removeSuffix(".log"))
                    }.getOrNull()
                    if (date != null && date.time < cutoff) f.delete()
                }
                name.startsWith("crash-") -> {
                    val ts = name.removePrefix("crash-").removeSuffix(".txt").toLongOrNull()
                    if (ts != null && ts < cutoff) f.delete()
                }
            }
        }
    }

    fun writeCrash(context: Context, throwable: Throwable, inMemoryLog: String) {
        try {
            val f = File(dir(context), "crash-${System.currentTimeMillis()}.txt")
            f.writeText(
                "time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n" +
                    "app: ${dev.finhorizons.ui.AppInfo.VERSION}\n" +
                    "thread: ${Thread.currentThread().name}\n\n" +
                    throwable.stackTraceToString() + "\n\n--- AppLog (session) ---\n" + inMemoryLog,
            )
        } catch (e: Throwable) {
        }
    }

    private fun readLastCrash(context: Context): String? {
        val files = dir(context).listFiles { f -> f.name.startsWith("crash-") }?.sortedBy { it.name } ?: return null
        val last = files.lastOrNull() ?: return null
        val text = runCatching { last.readText() }.getOrNull() ?: return null
        // crash уже залогирован — удаляем, чтобы не дублироваться при каждом старте
        last.delete()
        return text
    }
}
