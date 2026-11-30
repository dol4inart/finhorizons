package dev.finhorizons.core.db

import app.cash.sqldelight.SqlDriver
import app.cash.sqldelight.SqlPreparedStatement
import app.cash.sqldelight.db.SqlSchema

class ReadOnlyDriver(private val delegate: SqlDriver) : SqlDriver by delegate {
    override fun execute(
        identifier: String?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ) {
        throw IllegalStateException("База открыта только для чтения: версия схемы новее версии приложения")
    }
}

object NoOpSchema : SqlSchema {
    override val version: Int = Int.MAX_VALUE
    override fun create(driver: SqlDriver) {}
    override fun migrate(driver: SqlDriver, oldVersion: Int, newVersion: Int) {}
}
