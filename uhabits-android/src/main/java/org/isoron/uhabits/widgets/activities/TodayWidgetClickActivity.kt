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
package org.isoron.uhabits.widgets.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.activities.habits.list.ListHabitsActivity
import org.isoron.uhabits.receivers.WidgetReceiver

/**
 * Invisible activity that handles taps on the rows of the Today widget.
 *
 * A widget list can have only one kind of click target, but yes-or-no habits
 * should be toggled in place, while measurable habits need the number picker.
 */
class TodayWidgetClickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            handleClick()
        } catch (e: IllegalArgumentException) {
            // For example, the habit was deleted before the widget got refreshed
            Log.e("TodayWidgetClick", "could not process intent", e)
        }
        finish()
    }

    private fun handleClick() {
        val parser = (application as HabitsApplication).component.intentParser
        val click = parser.parseCheckmarkIntent(intent)
        if (click.habit.isNumerical) {
            startActivity(
                Intent(this, ListHabitsActivity::class.java).apply {
                    action = ListHabitsActivity.ACTION_EDIT
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra("habit", click.habit.id)
                    putExtra("timestamp", click.timestamp.unixTime)
                }
            )
        } else {
            sendBroadcast(
                Intent(this, WidgetReceiver::class.java).apply {
                    action = WidgetReceiver.ACTION_TOGGLE_REPETITION
                    data = intent.data
                    putExtra(
                        WidgetReceiver.EXTRA_SKIP,
                        intent.getBooleanExtra(WidgetReceiver.EXTRA_SKIP, false)
                    )
                }
            )
        }
    }
}
