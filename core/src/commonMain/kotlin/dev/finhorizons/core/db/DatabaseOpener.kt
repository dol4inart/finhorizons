package dev.finhorizons.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

object DatabaseOpener {
    const val sqliteMagic = "SQLite format 3"

    fun isSqliteFile(header: ByteArray): Boolean {
        val magic = sqliteMagic.toByteArray(Charsets.US_ASCII)
        if (header.size < magic.size + 1) return false
        return header.copyOfRange(0, magic.size).toString(Charsets.US_ASCII) == sqliteMagic &&
            header[magic.size] == 0.toByte()
    }

    fun userVersion(driver: SqlDriver): Long =
        driver.executeQuery(null, "PRAGMA user_version", { cursor ->
            QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L)
        }, 0).value

    fun isLegacyDatabase(driver: SqlDriver): Boolean {
        val tables = driver.executeQuery(
            null,
            "SELECT name FROM sqlite_master WHERE type='table'",
            { cursor ->
                val out = mutableListOf<String>()
                while (cursor.next().value) out.add(cursor.getString(0)!!)
                QueryResult.Value(out)
            },
            0,
        ).value
        if (!tables.contains("entries") || !tables.contains("meta")) return false
        val hasSchemaVersion = driver.executeQuery(
            null,
            "SELECT COUNT(*) FROM meta WHERE key = 'schema_version'",
            { cursor ->
                QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L)
            },
            0,
        ).value
        return hasSchemaVersion > 0L
    }

    fun open(driver: SqlDriver, filePath: String? = null, backupDir: String? = null): AppDatabase {
        var version = userVersion(driver)
        if (version > AppDatabase.Schema.version) {
            return AppDatabase(ReadOnlyDriver(driver))
        }
        if (version == 0L && isLegacyDatabase(driver)) {
            backup(filePath, backupDir)
            driver.execute(null, "PRAGMA user_version = 1", 0)
            version = 1L
        }
        if (version == 0L) {
            AppDatabase.Schema.create(driver)
            driver.execute(null, "PRAGMA user_version = ${AppDatabase.Schema.version}", 0)
        } else if (version < AppDatabase.Schema.version) {
            backup(filePath, backupDir)
            AppDatabase.Schema.migrate(driver, version, AppDatabase.Schema.version)
            driver.execute(null, "PRAGMA user_version = ${AppDatabase.Schema.version}", 0)
        }
        return AppDatabase(driver)
    }

    fun backup(filePath: String?, backupDir: String?) {
        if (filePath == null || backupDir == null) return
        if (!PlatformFiles.fileExists(filePath)) return
        PlatformFiles.ensureDir(backupDir)
        val stamp = PlatformFiles.nowIso()
            .replace(":", "-")
            .replace(".", "-")
            .take(40)
        PlatformFiles.copyFile(filePath, "$backupDir/backup_$stamp.sqlite")
    }
}
