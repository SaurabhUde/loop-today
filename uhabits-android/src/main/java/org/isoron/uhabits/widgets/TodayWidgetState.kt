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

/**
 * Short-lived state of the Today widgets, which lasts until a few seconds after the last tap.
 *
 * While it lasts, tapped habits stay visible even if completed, so that the user can tap them
 * again, and no row changes its position. It is kept in memory only: if the process is killed,
 * completed habits simply get hidden a bit earlier.
 */
object TodayWidgetState {
    private val tappedHabits = mutableSetOf<Long>()
    private val expandedWidgets = mutableSetOf<Int>()
    private var frozenOrder: List<Long>? = null

    @Synchronized
    fun onHabitTapped(habitId: Long, currentOrder: List<Long>) {
        if (frozenOrder == null) frozenOrder = currentOrder
        tappedHabits.add(habitId)
    }

    @get:Synchronized
    val isAnyExpanded: Boolean
        get() = expandedWidgets.isNotEmpty()

    /** Returns whether the widget is temporarily listing completed habits. */
    @Synchronized
    fun isExpanded(widgetId: Int): Boolean = widgetId in expandedWidgets

    @Synchronized
    fun toggleExpanded(widgetId: Int) {
        if (!expandedWidgets.remove(widgetId)) {
            expandedWidgets.add(widgetId)
        } else {
            tappedHabits.clear()
        }
    }

    @Synchronized
    fun reset() {
        tappedHabits.clear()
        expandedWidgets.clear()
        frozenOrder = null
    }

    @Synchronized
    fun arrange(
        items: List<TodayWidgetItem>,
        widgetId: Int,
        isHidingCompleted: Boolean
    ): List<TodayWidgetItem> {
        val order = frozenOrder.orEmpty().withIndex().associate { (index, id) -> id to index }
        return items
            .sortedBy { order[it.habit.id] ?: Int.MAX_VALUE }
            .filter {
                !it.isHandled ||
                    !isHidingCompleted ||
                    widgetId in expandedWidgets ||
                    it.habit.id in tappedHabits
            }
    }
}
