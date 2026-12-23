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
        ensureTriggersAndPillowSeed(driver)
        return AppDatabase(driver)
    }

    private const val PILLOW_ARTICLE = "Финансовая подушка"

    private val pillowSeedAndTriggers = listOf(
        "INSERT INTO articles(name, kind, temporal, critical, sort_order, hidden) " +
            "SELECT '$PILLOW_ARTICLE', 'расход', 0, 0, (SELECT COALESCE(MAX(sort_order), 0) + 1 FROM articles), 0 " +
            "WHERE NOT EXISTS(SELECT 1 FROM articles WHERE name = '$PILLOW_ARTICLE' AND kind = 'расход')",
        "INSERT INTO articles(name, kind, temporal, critical, sort_order, hidden) " +
            "SELECT '$PILLOW_ARTICLE', 'доход', 0, 0, (SELECT COALESCE(MAX(sort_order), 0) + 1 FROM articles), 0 " +
            "WHERE NOT EXISTS(SELECT 1 FROM articles WHERE name = '$PILLOW_ARTICLE' AND kind = 'доход')",
        "INSERT OR IGNORE INTO meta(key, value) SELECT 'pillow_article_expense', CAST(id AS TEXT) FROM articles WHERE name = '$PILLOW_ARTICLE' AND kind = 'расход' LIMIT 1",
        "INSERT OR IGNORE INTO meta(key, value) SELECT 'pillow_article_income', CAST(id AS TEXT) FROM articles WHERE name = '$PILLOW_ARTICLE' AND kind = 'доход' LIMIT 1",
        "DROP TRIGGER IF EXISTS pillow_op_ai",
        """CREATE TRIGGER pillow_op_ai AFTER INSERT ON pillow_ops WHEN NEW.entry_id IS NULL
BEGIN
    INSERT INTO entries(date, name, article_id, amount, note, grp, sort_order, fact)
    SELECT NEW.date, a.name, a.id, -NEW.amount, NEW.note, '',
           COALESCE((SELECT MAX(sort_order) FROM entries WHERE date = NEW.date), 0) + 1.0,
           0.0
    FROM articles a
    WHERE a.id = CAST((SELECT value FROM meta WHERE key = CASE WHEN NEW.amount < 0 THEN 'pillow_article_income' ELSE 'pillow_article_expense' END) AS INTEGER);
    UPDATE pillow_ops SET entry_id = last_insert_rowid() WHERE id = NEW.id;
END""",
        "DROP TRIGGER IF EXISTS pillow_op_au",
        """CREATE TRIGGER pillow_op_au AFTER UPDATE ON pillow_ops
WHEN NEW.entry_id IS NOT NULL
 AND EXISTS(SELECT 1 FROM entries e WHERE e.id = NEW.entry_id AND e.amount != -NEW.amount)
BEGIN
    UPDATE entries SET date = NEW.date, amount = -NEW.amount, note = NEW.note,
        article_id = CAST((SELECT value FROM meta WHERE key = CASE WHEN NEW.amount < 0 THEN 'pillow_article_income' ELSE 'pillow_article_expense' END) AS INTEGER)
    WHERE id = NEW.entry_id;
END""",
        "DROP TRIGGER IF EXISTS pillow_op_ad",
        """CREATE TRIGGER pillow_op_ad AFTER DELETE ON pillow_ops
WHEN OLD.entry_id IS NOT NULL
BEGIN
    DELETE FROM entries WHERE id = OLD.entry_id;
END""",
        "DROP TRIGGER IF EXISTS entries_pillow_au",
        """CREATE TRIGGER entries_pillow_au AFTER UPDATE ON entries
WHEN EXISTS(SELECT 1 FROM pillow_ops p WHERE p.entry_id = NEW.id AND p.amount != -NEW.amount)
BEGIN
    UPDATE pillow_ops SET date = NEW.date, amount = -NEW.amount, note = NEW.note WHERE entry_id = NEW.id;
END""",
        "DROP TRIGGER IF EXISTS entries_pillow_ad",
        """CREATE TRIGGER entries_pillow_ad AFTER DELETE ON entries
WHEN EXISTS(SELECT 1 FROM pillow_ops p WHERE p.entry_id = OLD.id)
BEGIN
    DELETE FROM pillow_ops WHERE entry_id = OLD.id;
END""",
    )

    // Also covers SQL inserts from the pillow trigger. Migration 5 uses the same UUID v4 layout.
    private const val UUID_V4 = """lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' ||
    substr(hex(randomblob(2)), 2) || '-' || substr('89ab', 1 + (random() & 3), 1) ||
    substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"""

    fun ensureTriggersAndPillowSeed(driver: SqlDriver) {
        for (table in listOf("articles", "entries")) {
            driver.execute(null, """CREATE TRIGGER IF NOT EXISTS ${table}_assign_uuid
                AFTER INSERT ON $table WHEN NEW.uuid = ''
                BEGIN UPDATE $table SET uuid = $UUID_V4 WHERE id = NEW.id; END""", 0)
            driver.execute(null, """CREATE TRIGGER IF NOT EXISTS ${table}_protect_uuid
                BEFORE UPDATE OF uuid ON $table WHEN OLD.uuid != '' AND NEW.uuid != OLD.uuid
                BEGIN SELECT RAISE(ABORT, 'immutable uuid'); END""", 0)
        }
        pillowSeedAndTriggers.forEach { driver.execute(null, it, 0) }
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
