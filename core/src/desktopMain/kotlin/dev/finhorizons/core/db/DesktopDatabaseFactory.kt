package dev.finhorizons.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

object DesktopDatabaseFactory {
    fun create(path: String, backupDir: String? = null): AppDatabase =
        DatabaseOpener.open(
            driver = JdbcSqliteDriver("jdbc:sqlite:$path"),
            filePath = path,
            backupDir = backupDir,
        )
}
