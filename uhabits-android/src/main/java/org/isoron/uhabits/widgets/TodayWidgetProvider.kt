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

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.models.HabitList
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
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        when (intent.action) {
            ACTION_TOGGLE_COMPLETED -> {
                TodayWidgetState.toggleExpanded(widgetId)
                scheduleReset(context)
            }
            ACTION_RESET -> TodayWidgetState.reset()
            ACTION_TOGGLE_REORDER -> {
                val isReordering = !isReordering(context, widgetId)
                setReordering(context, widgetId, isReordering)
                TodayWidgetState.reset()
                if (isReordering) sortManually(context)
            }
            ACTION_MOVE -> {
                val habitId = intent.getLongExtra(EXTRA_HABIT, -1)
                val offset = intent.getIntExtra(EXTRA_OFFSET, 0)
                if (offset != 0) {
                    sortManually(context)
                    TodayWidgetItem.move(getComponent(context).habitList, habitId, offset)
                }
            }
            else -> {
                super.onReceive(context, intent)
                return
            }
        }
        updateAll(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val items = TodayWidgetItem.loadAll(context)
        for (id in widgetIds) {
            manager.updateAppWidget(id, buildViews(context, id, items))
            manager.notifyAppWidgetViewDataChanged(id, R.id.todayWidgetList)
        }
    }

    override fun onDeleted(context: Context, widgetIds: IntArray) {
        for (id in widgetIds) setReordering(context, id, false)
    }

    private fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, TodayWidgetProvider::class.java)
        onUpdate(context, manager, manager.getAppWidgetIds(component))
    }

    private fun sortManually(context: Context) {
        val component = getComponent(context)
        component.preferences.defaultPrimaryOrder = HabitList.Order.BY_POSITION
        if (component.habitList.primaryOrder != HabitList.Order.BY_POSITION) {
            component.habitList.primaryOrder = HabitList.Order.BY_POSITION
        }
    }

    private fun buildViews(
        context: Context,
        widgetId: Int,
        items: List<TodayWidgetItem>
    ): RemoteViews {
        val component = getComponent(context)
        val factory = component.pendingIntentFactory
        val isReordering = isReordering(context, widgetId)
        val isHidingCompleted = component.preferences.isTodayWidgetHidingCompleted

        val listIntent = Intent(context, TodayWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            // Extras are ignored when intents are compared, so make it unique through its data
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }

        // Toggling through a broadcast is seamless, but a broadcast receiver may not open the
        // number picker. Therefore, go through an activity if there are measurable habits.
        val clickTemplate: PendingIntent = when {
            isReordering -> factory.todayWidgetMoveTemplate()
            items.any { it.habit.isNumerical } -> factory.todayWidgetClickTemplate()
            else -> factory.toggleCheckmarkTemplate()
        }

        var count =
            context.getString(R.string.today_widget_count, items.count { it.isDone }, items.size)
        if (isHidingCompleted) {
            count += if (TodayWidgetState.isExpanded(widgetId)) "  ▴" else "  ▾"
        }

        return RemoteViews(context.packageName, R.layout.widget_today).apply {
            setImageViewResource(
                R.id.todayWidgetBackground,
                if (component.preferences.isPureBlackEnabled) {
                    R.drawable.widget_today_background_black
                } else {
                    R.drawable.widget_today_background
                }
            )
            setInt(R.id.todayWidgetBackground, "setImageAlpha", component.preferences.widgetOpacity)
            setOnClickPendingIntent(R.id.todayWidgetHeader, factory.showHabitList())
            setTextViewText(R.id.todayWidgetDate, formatToday())

            setTextViewText(R.id.todayWidgetCount, count)
            setViewVisibility(R.id.todayWidgetCount, if (isReordering) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(
                R.id.todayWidgetCount,
                if (isHidingCompleted) {
                    getBroadcast(context, widgetId, ACTION_TOGGLE_COMPLETED)
                } else {
                    factory.showHabitList()
                }
            )

            setImageViewResource(
                R.id.todayWidgetReorder,
                if (isReordering) R.drawable.ic_today_check else R.drawable.ic_today_reorder
            )
            setContentDescription(
                R.id.todayWidgetReorder,
                context.getString(
                    if (isReordering) {
                        R.string.today_widget_finish_reordering
                    } else {
                        R.string.today_widget_reorder
                    }
                )
            )
            setOnClickPendingIntent(
                R.id.todayWidgetReorder,
                getBroadcast(context, widgetId, ACTION_TOGGLE_REORDER)
            )

            setRemoteAdapter(R.id.todayWidgetList, listIntent)
            setPendingIntentTemplate(R.id.todayWidgetList, clickTemplate)
            setEmptyView(R.id.todayWidgetList, R.id.todayWidgetEmpty)
            setTextViewText(
                R.id.todayWidgetEmpty,
                context.getString(
                    if (items.isEmpty()) R.string.no_habits else R.string.no_habits_left_to_do
                )
            )
        }
    }

    private fun formatToday(): String {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        val format = SimpleDateFormat(pattern, locale)
        format.timeZone = TimeZone.getTimeZone("GMT")
        return format.format(DateUtils.getTodayWithOffset().toJavaDate())
    }

    companion object {
        const val ACTION_MOVE = "org.isoron.uhabits.ACTION_TODAY_MOVE"
        private const val ACTION_RESET = "org.isoron.uhabits.ACTION_TODAY_RESET"
        private const val ACTION_TOGGLE_COMPLETED =
            "org.isoron.uhabits.ACTION_TODAY_TOGGLE_COMPLETED"
        private const val ACTION_TOGGLE_REORDER = "org.isoron.uhabits.ACTION_TODAY_TOGGLE_REORDER"
        private const val EXTRA_HABIT = "habit"
        private const val EXTRA_OFFSET = "offset"

        /** How long completed habits stay visible after the last tap. Android's minimum is 5 s. */
        private const val HIDE_DELAY_MILLIS = 5_000L

        /** Same, but after tapping the count to list all completed habits. */
        private const val HIDE_DELAY_EXPANDED_MILLIS = 10_000L

        /** Must be called before the status of the habit changes. */
        fun onHabitTapped(context: Context, habit: Habit) {
            val order = TodayWidgetItem.loadAll(context).mapNotNull { it.habit.id }
            TodayWidgetState.onHabitTapped(habit.id!!, order)
            scheduleReset(context)
        }

        /** Returns the rows that the given widget should display now. */
        fun getVisibleItems(context: Context, widgetId: Int): List<TodayWidgetItem> {
            val items = TodayWidgetItem.loadAll(context)
            if (isReordering(context, widgetId)) return items
            val isHidingCompleted = getComponent(context).preferences.isTodayWidgetHidingCompleted
            return TodayWidgetState.arrange(items, widgetId, isHidingCompleted)
        }

        fun getMoveFillIn(habit: Habit, offset: Int): Intent =
            Intent().putExtra(EXTRA_HABIT, habit.id!!).putExtra(EXTRA_OFFSET, offset)

        fun isReordering(context: Context, widgetId: Int): Boolean =
            getStorage(context).getBoolean("reordering-$widgetId", false)

        private fun setReordering(context: Context, widgetId: Int, value: Boolean) {
            val editor = getStorage(context).edit()
            if (value) {
                editor.putBoolean("reordering-$widgetId", true)
            } else {
                editor.remove("reordering-$widgetId")
            }
            editor.apply()
        }

        /** Hides completed habits after a delay. Each call restarts the countdown. */
        private fun scheduleReset(context: Context) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val delay =
                if (TodayWidgetState.isAnyExpanded) HIDE_DELAY_EXPANDED_MILLIS else HIDE_DELAY_MILLIS
            val time = SystemClock.elapsedRealtime() + delay
            val intent =
                getBroadcast(context, AppWidgetManager.INVALID_APPWIDGET_ID, ACTION_RESET)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                manager.setExact(AlarmManager.ELAPSED_REALTIME, time, intent)
            } else {
                manager.set(AlarmManager.ELAPSED_REALTIME, time, intent)
            }
        }

        private fun getBroadcast(context: Context, widgetId: Int, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                widgetId,
                Intent(context, TodayWidgetProvider::class.java).apply {
                    this.action = action
                    flags = Intent.FLAG_RECEIVER_FOREGROUND
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        private fun getComponent(context: Context) =
            (context.applicationContext as HabitsApplication).component

        private fun getStorage(context: Context) =
            context.getSharedPreferences("today_widget", Context.MODE_PRIVATE)
    }
}
