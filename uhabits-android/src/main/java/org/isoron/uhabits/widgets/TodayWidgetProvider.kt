/*
 * Copyright (C) 2016-2021 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package org.isoron.uhabits.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.widget.RemoteViews
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.core.utils.DateUtils
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Home-screen widget that lists every active habit with its status for today.
 *
 * The rows themselves are produced by [TodayWidgetService]. Unlike the other
 * widgets, this one is not tied to particular habits, so it needs no
 * configuration screen.
 */
class TodayWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_COMPLETED) {
            val id = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
            setCompletedVisible(context, id, !isCompletedVisible(context, id))
            onUpdate(context, AppWidgetManager.getInstance(context), intArrayOf(id))
        } else {
            super.onReceive(context, intent)
        }
    }

    override fun onDeleted(context: Context, widgetIds: IntArray) {
        val editor = getStorage(context).edit()
        for (id in widgetIds) editor.remove(getKey(id))
        editor.apply()
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val items = TodayWidgetItem.loadAll(context)
        for (id in widgetIds) {
            manager.updateAppWidget(id, buildViews(context, id, items))
            manager.notifyAppWidgetViewDataChanged(id, R.id.todayWidgetList)
        }
    }

    private fun buildViews(
        context: Context,
        widgetId: Int,
        items: List<TodayWidgetItem>
    ): RemoteViews {
        val showCompleted = isCompletedVisible(context, widgetId)
        val component = (context.applicationContext as HabitsApplication).component
        val factory = component.pendingIntentFactory

        val listIntent = Intent(context, TodayWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            // Extras are ignored when intents are compared, so make it unique through its data
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }

        // Toggling through a broadcast is seamless, but a broadcast receiver may not open the
        // number picker. Therefore, go through an activity if there are measurable habits.
        val clickTemplate: PendingIntent =
            if (items.any { it.habit.isNumerical }) {
                factory.todayWidgetClickTemplate()
            } else {
                factory.toggleCheckmarkTemplate()
            }

        return RemoteViews(context.packageName, R.layout.widget_today).apply {
            setInt(R.id.todayWidgetBackground, "setImageAlpha", component.preferences.widgetOpacity)
            setTextViewText(R.id.todayWidgetDate, formatToday())
            val count =
                context.getString(R.string.today_widget_count, items.count { it.isDone }, items.size)
            setTextViewText(R.id.todayWidgetCount, if (showCompleted) "$count  ▴" else "$count  ▾")
            setOnClickPendingIntent(R.id.todayWidgetCount, toggleCompletedIntent(context, widgetId))
            setTextViewText(
                R.id.todayWidgetEmpty,
                context.getString(
                    if (items.isEmpty()) R.string.no_habits else R.string.no_habits_left_to_do
                )
            )
            setOnClickPendingIntent(R.id.todayWidgetHeader, factory.showHabitList())
            setRemoteAdapter(R.id.todayWidgetList, listIntent)
            setEmptyView(R.id.todayWidgetList, R.id.todayWidgetEmpty)
            setPendingIntentTemplate(R.id.todayWidgetList, clickTemplate)
        }
    }

    private fun toggleCompletedIntent(context: Context, widgetId: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            widgetId,
            Intent(context, TodayWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_COMPLETED
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun formatToday(): String {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        val format = SimpleDateFormat(pattern, locale)
        format.timeZone = TimeZone.getTimeZone("GMT")
        return format.format(DateUtils.getTodayWithOffset().toJavaDate())
    }

    companion object {
        private const val ACTION_TOGGLE_COMPLETED = "org.isoron.uhabits.ACTION_TODAY_TOGGLE_COMPLETED"

        /** Change this to true to list completed habits in newly added widgets. */
        private const val SHOW_COMPLETED_BY_DEFAULT = false

        fun isCompletedVisible(context: Context, widgetId: Int): Boolean =
            getStorage(context).getBoolean(getKey(widgetId), SHOW_COMPLETED_BY_DEFAULT)

        private fun setCompletedVisible(context: Context, widgetId: Int, visible: Boolean) =
            getStorage(context).edit().putBoolean(getKey(widgetId), visible).apply()

        private fun getStorage(context: Context) =
            context.getSharedPreferences("today_widget", Context.MODE_PRIVATE)

        private fun getKey(widgetId: Int) = "show-completed-$widgetId"
    }
}
