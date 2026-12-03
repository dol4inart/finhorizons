package dev.finhorizons.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import dev.finhorizons.QuickEntryActivity
import dev.finhorizons.R

class QuickEntryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, buildViews(context, id)) }
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickEntryWidgetProvider::class.java))
            ids.forEach { id -> manager.updateAppWidget(id, buildViews(context, id)) }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }

        private fun activityIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, QuickEntryActivity::class.java).apply {
                this.action = action
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun buildViews(context: Context, appWidgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_entry)
            views.setOnClickPendingIntent(R.id.widget_btn_expense, activityIntent(context, QuickEntryActivity.ACTION_NEW_EXPENSE))
            views.setOnClickPendingIntent(R.id.widget_btn_income, activityIntent(context, QuickEntryActivity.ACTION_NEW_INCOME))
            val service = Intent(context, QuickEntryWidgetService::class.java).apply {
                data = Uri.parse("widget://$appWidgetId")
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            views.setRemoteAdapter(R.id.widget_list, service)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            return views
        }
    }
}
