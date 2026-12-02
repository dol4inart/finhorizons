package dev.finhorizons.core.db

import java.io.File
import java.time.Instant
import java.time.ZoneId

object AutoBackup {
    const val PREFIX = "finhorizons-backup-"
    const val SUFFIX = ".sqlite"
    const val DEFAULT_KEEP_COPIES = 10
    const val DEFAULT_KEEP_DAYS = 0

    fun timestampName(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val lt = now.atZone(zone).toLocalDateTime()
        return "%04d%02d%02d-%02d%02d%02d".format(lt.year, lt.monthValue, lt.dayOfMonth, lt.hour, lt.minute, lt.second)
    }

    fun isBackupName(name: String): Boolean =
        name.startsWith(PREFIX) && name.endsWith(SUFFIX) && name.length > PREFIX.length + SUFFIX.length

    fun timestampOf(name: String): Instant? {
        if (!isBackupName(name)) return null
        val body = name.removePrefix(PREFIX).removeSuffix(SUFFIX)
        if (body.length != 15) return null
        val ints = listOf(
            body.substring(0, 4).toIntOrNull() ?: return null,
            body.substring(4, 6).toIntOrNull() ?: return null,
            body.substring(6, 8).toIntOrNull() ?: return null,
            body.substring(9, 11).toIntOrNull() ?: return null,
            body.substring(11, 13).toIntOrNull() ?: return null,
            body.substring(13, 15).toIntOrNull() ?: return null,
        )
        return java.time.LocalDateTime.of(ints[0], ints[1], ints[2], ints[3], ints[4], ints[5])
            .atZone(ZoneId.systemDefault()).toInstant()
    }

    fun snapshot(dbPath: String, dirPath: String, name: String = timestampName()): File? {
        val src = File(dbPath)
        if (!src.exists()) return null
        val dir = File(dirPath)
        if (!dir.exists() && !dir.mkdirs()) return null
        val dst = File(dir, "$PREFIX$name$SUFFIX")
        return try {
            src.copyTo(dst, overwrite = true)
            dst
        } catch (e: Exception) {
            null
        }
    }

    fun prune(dirPath: String, keepCopies: Int, keepDays: Int) {
        val dir = File(dirPath)
        if (!dir.isDirectory) return
        val backups = dir.listFiles()?.filter { isBackupName(it.name) } ?: return
        var kept = backups.sortedByDescending { it.name }
        if (keepDays > 0) {
            val cutoff = Instant.now().minusSeconds(keepDays * 24L * 3600)
            kept = kept.filter { f ->
                val ts = timestampOf(f.name) ?: return@filter false
                ts.isAfter(cutoff)
            }
        }
        val toKeep = kept.take(keepCopies.coerceAtLeast(1)).map { it.name }.toSet()
        backups.forEach { if (it.name !in toKeep) it.delete() }
    }
}
