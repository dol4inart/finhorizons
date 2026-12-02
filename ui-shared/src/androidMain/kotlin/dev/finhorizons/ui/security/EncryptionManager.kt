package dev.finhorizons.ui.security

import android.content.Context
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.security.KeyVault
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

    fun unwrapWithPin(context: Context, pin: String): ByteArray? =
        prefs(context).getString(KEY_WRAP_PIN, null)?.let { KeyVault.unwrap(it, pin) }

    fun unwrapWithMaster(context: Context, master: String): ByteArray? =
        prefs(context).getString(KEY_WRAP_MASTER, null)?.let { KeyVault.unwrap(it, master) }

    fun rewrapPin(context: Context, key: ByteArray, newPin: String) = wrapPin(context, key, newPin)

    private fun sqlLiteral(s: String): String = s.replace("'", "''")

    private fun cleanSideFiles(path: String) {
        listOf("$path-journal", "$path-wal", "$path-shm").forEach { File(it).delete() }
    }

    fun encrypt(context: Context, rawKey: ByteArray): Boolean {
        SQLiteDatabase.loadLibs(context)
        val path = dbFile(context).absolutePath
        val tmp = "$path.enc-tmp"
        File(tmp).delete()
        val db = try {
            SQLiteDatabase.openDatabase(path, "", null, SQLiteDatabase.OPEN_READWRITE)
        } catch (e: Exception) {
            return false
        }
        return try {
            db.execSQL("ATTACH DATABASE '${sqlLiteral(tmp)}' AS enc KEY \"x'${rawKey.joinToString("") { "%02x".format(it) }}\"")
            db.execSQL("SELECT sqlcipher_export('enc')")
            db.execSQL("DETACH DATABASE enc")
            db.close()
            cleanSideFiles(path)
            File(path).delete()
            if (!File(tmp).renameTo(File(path))) return false
            true
        } catch (e: Exception) {
            try {
                db.close()
            } catch (e2: Exception) {
            }
            File(tmp).delete()
            false
        }
    }

    fun decrypt(context: Context, rawKey: ByteArray): Boolean {
        SQLiteDatabase.loadLibs(context)
        val path = dbFile(context).absolutePath
        val tmp = "$path.plain-tmp"
        File(tmp).delete()
        val db = try {
            SQLiteDatabase.openDatabase(
                path,
                rawKey.joinToString("") { "%02x".format(it) },
                null,
                SQLiteDatabase.OPEN_READWRITE,
            )
        } catch (e: Exception) {
            return false
        }
        return try {
            db.execSQL("ATTACH DATABASE '${sqlLiteral(tmp)}' AS plain KEY ''")
            db.execSQL("SELECT sqlcipher_export('plain')")
            db.execSQL("DETACH DATABASE plain")
            db.close()
            cleanSideFiles(path)
            File(path).delete()
            if (!File(tmp).renameTo(File(path))) return false
            prefs(context).edit().remove(KEY_WRAP_PIN).remove(KEY_WRAP_MASTER).apply()
            true
        } catch (e: Exception) {
            try {
                db.close()
            } catch (e2: Exception) {
            }
            File(tmp).delete()
            false
        }
    }
}
