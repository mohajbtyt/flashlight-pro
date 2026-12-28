package com.flashlightpro.app.ui

import android.view.HapticFeedbackConstants
import android.view.View

/** A short tick that needs no VIBRATE permission and respects the system setting. */
fun View.performClickHaptic() {
    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
}
