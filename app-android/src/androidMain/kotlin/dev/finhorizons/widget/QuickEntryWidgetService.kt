package dev.finhorizons.widget

import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import dev.finhorizons.QuickEntryActivity
import dev.finhorizons.R
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.core.model.Money
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.todayIn

class QuickEntryWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val context: android.content.Context) : RemoteViewsFactory {

        private data class Row(val id: Long, val dateText: String, val name: String, val amountText: String)

        private var rows: List<Row> = emptyList()

        override fun onCreate() {}
        override fun onDestroy() {}

        @OptIn(kotlin.time.ExperimentalTime::class)
        override fun onDataSetChanged() {
            val repo = CoreRepository(AndroidDatabaseFactory.create(context))
            val settings = repo.settings()
            val today = kotlin.time.Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault())
            val to = today.plus(settings.quickDays, DateTimeUnit.DAY)
            rows = repo.entriesBetween(today, to)
                .filter { it.entry.factK == null }
                .sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }))
                .take(20)
                .map {
                    Row(
                        id = it.entry.id,
                        dateText = it.entry.date.dayOfMonth.toString().padStart(2, '0') + "." +
                            it.entry.date.monthNumber.toString().padStart(2, '0'),
                        name = it.entry.name.ifEmpty { it.articleName },
                        amountText = Money.formatRu(it.entry.amountK) + " ₽",
                    )
                }
        }

        override fun getCount(): Int = rows.size

        override fun getViewAt(position: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_entry_row)
            val row = rows[position]
            views.setTextViewText(R.id.widget_row_date, row.dateText)
            views.setTextViewText(R.id.widget_row_name, row.name)
            views.setTextViewText(R.id.widget_row_amount, row.amountText)
            val fillIn = Intent().apply {
                action = QuickEntryActivity.ACTION_SET_FACT
                putExtra(QuickEntryActivity.EXTRA_ENTRY_ID, row.id)
            }
            views.setOnClickFillInIntent(R.id.widget_row, fillIn)
            return views
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = rows.getOrNull(position)?.id ?: position.toLong()
        override fun hasStableIds(): Boolean = true
    }
}
