package com.emtiaj.dndscheduler.ui.util

import android.content.Context
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.model.FocusMode

fun modeLabel(ctx: Context, mode: FocusMode, short: Boolean = false): String = ctx.getString(
    when (mode) {
        FocusMode.PRIORITY -> if (short) R.string.mode_priority_short else R.string.mode_priority
        FocusMode.ALARMS -> if (short) R.string.mode_alarms_short else R.string.mode_alarms
        FocusMode.SILENCE -> if (short) R.string.mode_silence_short else R.string.mode_silence
    }
)

fun modeDescription(ctx: Context, mode: FocusMode): String = ctx.getString(
    when (mode) {
        FocusMode.PRIORITY -> R.string.mode_priority_desc
        FocusMode.ALARMS -> R.string.mode_alarms_desc
        FocusMode.SILENCE -> R.string.mode_silence_desc
    }
)
