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

import android.content.Context
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.activities.habits.list.views.toShortString
import org.isoron.uhabits.core.models.Entry
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.models.HabitList
import org.isoron.uhabits.core.models.NumericalHabitType
import org.isoron.uhabits.core.utils.DateUtils

/**
 * Status of a single habit today, as displayed by one row of the Today widget.
 *
 * To change which habits the widget shows, edit [loadAll]. To change what
 * counts as done, edit [isDone].
 */
class TodayWidgetItem(
    val habit: Habit,
    val value: Int,
    private val areQuestionMarksEnabled: Boolean
) {
    /** Nothing was entered today, and the user wants to tell that apart from "no" or zero. */
    private val isMissing: Boolean = areQuestionMarksEnabled && value == Entry.UNKNOWN

    /** The user explicitly answered "no". */
    private val isFailed: Boolean =
        areQuestionMarksEnabled && !habit.isNumerical && value == Entry.NO

    val isSkipped: Boolean = value == Entry.SKIP

    val isDone: Boolean = when {
        isSkipped -> true
        !habit.isNumerical -> value == Entry.YES_MANUAL || value == Entry.YES_AUTO
        value < 0 -> false
        habit.targetType == NumericalHabitType.AT_MOST -> value / 1000.0 <= habit.targetValue
        else -> value / 1000.0 >= habit.targetValue
    }

    /** Nothing is left to enter, so the habit can be hidden. */
    val isHandled: Boolean = isDone || isFailed

    val iconId: Int = when {
        isMissing -> R.drawable.ic_today_missing
        isFailed -> R.drawable.ic_today_failed
        isSkipped -> R.drawable.ic_today_skipped
        // Nothing was entered today, but the habit's schedule is already satisfied
        !habit.isNumerical && value == Entry.YES_AUTO -> R.drawable.ic_today_not_due
        isDone -> R.drawable.ic_today_done
        else -> R.drawable.ic_today_pending
    }

    /** Progress of a measurable habit, such as "3 / 8 km". Empty for yes-or-no habits. */
    val progress: String = when {
        !habit.isNumerical || isSkipped -> ""
        else -> {
            val current =
                if (isMissing) "?" else (value.coerceAtLeast(0) / 1000.0).toShortString()
            "$current / ${habit.targetValue.toShortString()} ${habit.unit}".trim()
        }
    }

    companion object {
        /** Returns all habits that are not archived, in the same order as the main screen. */
        fun loadAll(context: Context): List<TodayWidgetItem> {
            val component = (context.applicationContext as HabitsApplication).component
            val habits = component.habitList
            val prefs = component.preferences

            // The main screen applies the sort order, but it may not have been opened yet
            if (habits.primaryOrder != prefs.defaultPrimaryOrder) {
                habits.primaryOrder = prefs.defaultPrimaryOrder
            }
            if (habits.secondaryOrder != prefs.defaultSecondaryOrder) {
                habits.secondaryOrder = prefs.defaultSecondaryOrder
            }

            val today = DateUtils.getTodayWithOffset()
            return habits
                .filter { !it.isArchived }
                .map {
                    TodayWidgetItem(
                        habit = it,
                        value = it.computedEntries.get(today).value,
                        areQuestionMarksEnabled = prefs.areQuestionMarksEnabled
                    )
                }
        }

        /** Swaps a habit with the active habit above it (offset -1) or below it (offset 1). */
        fun move(habits: HabitList, habitId: Long, offset: Int) {
            val active = habits.filter { !it.isArchived }
            val from = active.indexOfFirst { it.id == habitId }
            val target = active.getOrNull(from + offset)
            if (from >= 0 && target != null) habits.reorder(active[from], target)
        }
    }
}
