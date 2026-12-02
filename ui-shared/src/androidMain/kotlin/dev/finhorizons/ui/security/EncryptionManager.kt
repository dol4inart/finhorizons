package dev.finhorizons.ui.security

import android.content.Context
import app.cash.sqldelight.db.QueryResult
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.db.AppDatabase
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.security.KeyVault
import dev.finhorizons.ui.AppLog
import java.io.File
import java.io.RandomAccessFile
import net.sqlcipher.database.SQLiteDatabase

object EncryptionManager {

    private const val PREFS = "security_prefs"
    private const val KEY_WRAP_PIN = "db_key_wrap_pin"
    private const val KEY_WRAP_MASTER = "db_key_wrap_master"

    fun dbFile(context: Context): File = context.getDatabasePath(AndroidDatabaseFactory.DEFAULT_NAME)

    fun isEncryptedFile(context: Context): Boolean {
        val f = dbFile(context)
        if (!f.exists() || f.length() < 16L) return false
        val header = ByteArray(16)
        RandomAccessFile(f, "r").use { it.readFully(header) }
        return !DatabaseOpener.isSqliteFile(header.copyOfRange(0, 16))
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun wrapPin(context: Context, key: ByteArray, pin: String) {
        prefs(context).edit().putString(KEY_WRAP_PIN, KeyVault.wrap(key, pin)).apply()
    }

    fun wrapMaster(context: Context, key: ByteArray, master: String) {
        prefs(context).edit().putString(KEY_WRAP_MASTER, KeyVault.wrap(key, master)).apply()
    }

    fun hasPinWrap(context: Context): Boolean = prefs(context).contains(KEY_WRAP_PIN)

    fun hasMasterWrap(context: Context): Boolean = prefs(context).contains(KEY_WRAP_MASTER)

    fun clearPinWrap(context: Context) {
        prefs(context).edit().remove(KEY_WRAP_PIN).apply()
    }

    fun syncEncryptionState(context: Context) {
        if (!isEncryptedFile(context)) {
            prefs(context).edit().remove(KEY_WRAP_PIN).remove(KEY_WRAP_MASTER).apply()
        }
    }

    fun unwrapWithPin(context: Context, pin: String): ByteArray? =
        prefs(context).getString(KEY_WRAP_PIN, null)?.let { KeyVault.unwrap(it, pin) }

    fun unwrapWithMaster(context: Context, master: String): ByteArray? =
        prefs(context).getString(KEY_WRAP_MASTER, null)?.let { KeyVault.unwrap(it, master) }

    fun rewrapPin(context: Context, key: ByteArray, newPin: String) = wrapPin(context, key, newPin)

    private fun sqlLiteral(s: String): String = s.replace("'", "''")

    fun hexKey(rawKey: ByteArray): String = rawKey.joinToString("") { "%02x".format(it) }

    private fun verifyCipherOpen(context: Context, name: String, rawKey: ByteArray): Boolean {
        return try {
            SQLiteDatabase.loadLibs(context)
            val (_, driver) = AndroidDatabaseFactory.createWithDriver(
                context,
                name,
                null,
                net.sqlcipher.database.SupportFactory(hexKey(rawKey).toByteArray()),
            )
            val version = driver.executeQuery(
                null,
                "PRAGMA user_version",
                { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L) },
                0,
            ).value
            driver.close()
            AppLog.add("verify: cipher open ok, user_version=$version")
            true
        } catch (e: Throwable) {
            AppLog.add("verify: cipher open FAILED: $e")
            false
        }
    }

    private fun verifyPlainOpen(context: Context, name: String): Boolean {
        return try {
            val (_, driver) = AndroidDatabaseFactory.createWithDriver(context, name, null)
            val version = driver.executeQuery(
                null,
                "PRAGMA user_version",
                { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L) },
                0,
            ).value
            driver.close()
            AppLog.add("verify: plain open ok, user_version=$version")
            true
        } catch (e: Throwable) {
            AppLog.add("verify: plain open FAILED: $e")
            false
        }
    }

    private fun cleanSideFiles(path: String) {
        listOf("$path-journal", "$path-wal", "$path-shm").forEach { File(it).delete() }
    }

    fun encrypt(context: Context, rawKey: ByteArray): Boolean {
        AppLog.add("encrypt: start")
        SQLiteDatabase.loadLibs(context)
        val path = dbFile(context).absolutePath
        val tmp = "$path.enc-tmp"
        File(tmp).delete()
        val db = try {
            SQLiteDatabase.openDatabase(path, "", null, SQLiteDatabase.CREATE_IF_NECESSARY)
        } catch (e: Throwable) {
            AppLog.add("encrypt: open plain failed: $e")
            return false
        }
        return try {
            AppLog.add("encrypt: plain opened, attaching target")
            db.rawExecSQL("ATTACH DATABASE '${sqlLiteral(tmp)}' AS enc KEY '${sqlLiteral(hexKey(rawKey))}'")
            db.rawExecSQL("SELECT sqlcipher_export('enc')")
            db.rawExecSQL("PRAGMA enc.user_version = ${AppDatabase.Schema.version}")
            db.rawExecSQL("DETACH DATABASE enc")
            db.close()
            val tmpName = File(tmp).name
            if (!verifyCipherOpen(context, tmpName, rawKey)) {
                AppLog.add("encrypt: verification failed, plain db untouched")
                File(tmp).delete()
                return false
            }
            cleanSideFiles(path)
            File(path).delete()
            if (!File(tmp).renameTo(File(path))) {
                AppLog.add("encrypt: rename failed")
                return false
            }
            AppLog.add("encrypt: done, db is now encrypted")
            true
        } catch (e: Throwable) {
            AppLog.add("encrypt: export failed: $e")
            try {
                db.close()
            } catch (e2: Exception) {
            }
            File(tmp).delete()
            false
        }
    }

    fun decrypt(context: Context, rawKey: ByteArray): Boolean {
        AppLog.add("decrypt: start")
        SQLiteDatabase.loadLibs(context)
        val path = dbFile(context).absolutePath
        val tmp = "$path.plain-tmp"
        File(tmp).delete()
        val db = try {
            SQLiteDatabase.openDatabase(
                path,
                hexKey(rawKey),
                null,
                SQLiteDatabase.CREATE_IF_NECESSARY,
            )
        } catch (e: Throwable) {
            AppLog.add("decrypt: open encrypted failed: $e")
            return false
        }
        return try {
            AppLog.add("decrypt: opened, attaching plain target")
            db.rawExecSQL("ATTACH DATABASE '${sqlLiteral(tmp)}' AS plain KEY ''")
            db.rawExecSQL("SELECT sqlcipher_export('plain')")
            db.rawExecSQL("PRAGMA plain.user_version = ${AppDatabase.Schema.version}")
            db.rawExecSQL("DETACH DATABASE plain")
            db.close()
            val tmpName = File(tmp).name
            if (!verifyPlainOpen(context, tmpName)) {
                AppLog.add("decrypt: verification failed, encrypted db untouched")
                File(tmp).delete()
                return false
            }
            cleanSideFiles(path)
            File(path).delete()
            if (!File(tmp).renameTo(File(path))) {
                AppLog.add("decrypt: rename failed")
                return false
            }
            prefs(context).edit().remove(KEY_WRAP_PIN).remove(KEY_WRAP_MASTER).apply()
            AppLog.add("decrypt: done, db is now plain")
            true
        } catch (e: Throwable) {
            AppLog.add("decrypt: export failed: $e")
            try {
                db.close()
            } catch (e2: Exception) {
            }
            File(tmp).delete()
            false
        }
    }
}
