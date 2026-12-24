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

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import org.isoron.platform.gui.toInt
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.core.ui.views.DarkTheme
import org.isoron.uhabits.receivers.WidgetReceiver

/** Provides the rows of [TodayWidgetProvider]. */
class TodayWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TodayRemoteViewsFactory(
            applicationContext,
            intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        )
}

internal class TodayRemoteViewsFactory(
    private val context: Context,
    private val widgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TodayWidgetItem> = emptyList()
    private var isReordering = false
    private val theme = DarkTheme()

    override fun onCreate() = Unit

    override fun onDestroy() = Unit

    override fun onDataSetChanged() {
        isReordering = TodayWidgetProvider.isReordering(context, widgetId)
        items = TodayWidgetProvider.getVisibleItems(context, widgetId)
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews? {
        val item = items.getOrNull(position) ?: return null
        return if (isReordering) buildReorderRow(item, position) else buildRow(item)
    }

    private fun buildRow(item: TodayWidgetItem): RemoteViews {
        val factory = (context.applicationContext as HabitsApplication).component.pendingIntentFactory
        val nameColor = if (item.isHandled) R.color.white_aa else R.color.white
        return RemoteViews(context.packageName, R.layout.widget_today_row).apply {
            setImageViewResource(R.id.todayRowIcon, item.iconId)
            setInt(R.id.todayRowIcon, "setColorFilter", theme.color(item.habit.color).toInt())
            setTextViewText(R.id.todayRowName, item.habit.name)
            setTextColor(R.id.todayRowName, ContextCompat.getColor(context, nameColor))
            setTextViewText(R.id.todayRowProgress, item.progress)
            // No date is included, so that a tap always refers to the current day
            setOnClickFillInIntent(
                R.id.todayRow,
                factory.showHabitFillIn(item.habit).putExtra(WidgetReceiver.EXTRA_TODAY_WIDGET, true)
            )
        }
    }

    private fun buildReorderRow(item: TodayWidgetItem, position: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_today_reorder_row).apply {
            setTextViewText(R.id.todayReorderName, item.habit.name)
            setTextColor(R.id.todayReorderName, theme.color(item.habit.color).toInt())
            setViewVisibility(
                R.id.todayReorderUp,
                if (position > 0) View.VISIBLE else View.INVISIBLE
            )
            setViewVisibility(
                R.id.todayReorderDown,
                if (position < items.lastIndex) View.VISIBLE else View.INVISIBLE
            )
            setOnClickFillInIntent(
                R.id.todayReorderUp,
                TodayWidgetProvider.getMoveFillIn(item.habit, -1)
            )
            setOnClickFillInIntent(
                R.id.todayReorderDown,
                TodayWidgetProvider.getMoveFillIn(item.habit, 1)
            )
        }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 2

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.habit?.id ?: -1L

    override fun hasStableIds(): Boolean = true
}
