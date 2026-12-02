package dev.finhorizons.core.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import java.io.File
import java.io.RandomAccessFile

object AndroidDatabaseFactory {
    const val DEFAULT_NAME = "finhorizons.db"

    fun create(context: Context, name: String = DEFAULT_NAME, backupDir: String? = null): AppDatabase =
        createWithDriver(context, name, backupDir).first

    fun createWithDriver(
        context: Context,
        name: String = DEFAULT_NAME,
        backupDir: String? = null,
        helperFactory: SupportSQLiteOpenHelper.Factory? = null,
    ): Pair<AppDatabase, SqlDriver> {
        if (helperFactory != null) {
            val encryptedDriver = AndroidSqliteDriver(AppDatabase.Schema, context, name, helperFactory)
            return AppDatabase(encryptedDriver) to encryptedDriver
        }
        val path = context.getDatabasePath(name).absolutePath
        if (File(path).exists() && !isPlainFile(path)) {
            throw IllegalStateException("database is encrypted: a key is required to open it")
        }
        val path = context.getDatabasePath(name).absolutePath
        val version = readVersion(path)
        val driver: SqlDriver = when {
            version > AppDatabase.Schema.version ->
                ReadOnlyDriver(AndroidSqliteDriver(NoOpSchema, context, name))
            version == 0L && isLegacyFile(path) -> {
                DatabaseOpener.backup(path, backupDir)
                setVersion(path, 1L)
                AndroidSqliteDriver(AppDatabase.Schema, context, name)
            }
            else -> AndroidSqliteDriver(AppDatabase.Schema, context, name)
        }
        if (driver !is ReadOnlyDriver) DatabaseOpener.ensurePillowSeed(driver)
        return AppDatabase(driver) to driver
    }

    private fun isPlainFile(path: String): Boolean {
        if (!File(path).exists() || File(path).length() < 16L) return true
        val header = ByteArray(16)
        RandomAccessFile(path, "r").use { it.readFully(header) }
        return DatabaseOpener.isSqliteFile(header.copyOfRange(0, 16))
    }

    private fun readVersion(path: String): Long {
        if (!File(path).exists()) return 0L
        return SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA user_version", null).use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
        }
    }

    private fun setVersion(path: String, version: Long) {
        SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("PRAGMA user_version = $version")
        }
    }

    private fun isLegacyFile(path: String): Boolean {
        if (!File(path).exists()) return false
        return SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                val out = mutableListOf<String>()
                while (c.moveToNext()) out.add(c.getString(0))
                out
            }
            if (!tables.contains("entries") || !tables.contains("meta")) return@use false
            db.rawQuery("SELECT COUNT(*) FROM meta WHERE key='schema_version'", null).use { c ->
                c.moveToFirst() && c.getLong(0) > 0
            }
        }
    }
}
