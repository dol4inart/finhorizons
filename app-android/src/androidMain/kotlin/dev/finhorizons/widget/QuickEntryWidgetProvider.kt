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

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            updateAll(context)
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_REFRESH = "dev.finhorizons.widget.ACTION_REFRESH"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickEntryWidgetProvider::class.java))
            ids.forEach { id -> manager.updateAppWidget(id, buildViews(context, id)) }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }

        private fun activityIntent(context: Context, action: String, requestCode: Int, mutable: Boolean = false): PendingIntent {
            val intent = Intent(context, QuickEntryActivity::class.java).apply {
                this.action = action
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val flags = if (mutable) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            }
            return PendingIntent.getActivity(context, requestCode, intent, flags)
        }

        private fun buildViews(context: Context, appWidgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_entry)
            views.setOnClickPendingIntent(
                R.id.widget_btn_expense,
                activityIntent(context, QuickEntryActivity.ACTION_NEW_EXPENSE, 1),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_income,
                activityIntent(context, QuickEntryActivity.ACTION_NEW_INCOME, 2),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_refresh,
                PendingIntent.getBroadcast(
                    context,
                    3,
                    Intent(context, QuickEntryWidgetProvider::class.java).apply { action = ACTION_REFRESH },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            val template = activityIntent(context, QuickEntryActivity.ACTION_SET_FACT, 4, mutable = true)
            views.setPendingIntentTemplate(R.id.widget_list, template)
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
