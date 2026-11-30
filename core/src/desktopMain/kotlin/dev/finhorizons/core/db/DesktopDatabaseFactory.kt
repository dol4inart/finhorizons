package dev.finhorizons.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

object DesktopDatabaseFactory {
    fun create(path: String, backupDir: String? = null): AppDatabase =
        createWithDriver(path, backupDir).first

    fun createWithDriver(path: String, backupDir: String? = null): Pair<AppDatabase, SqlDriver> {
        val driver = JdbcSqliteDriver("jdbc:sqlite:$path")
        return DatabaseOpener.open(driver, filePath = path, backupDir = backupDir) to driver
    }
}
