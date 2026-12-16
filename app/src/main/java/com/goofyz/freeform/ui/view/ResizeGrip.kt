package com.goofyz.freeform.ui.view

import android.content.Context
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.goofyz.freeform.app.MiFreeform

/** Fade the grip without shrinking its touch target or changing window opacity. */
class ResizeGrip(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val prefs = context.getSharedPreferences(MiFreeform.APP_SETTINGS_NAME, Context.MODE_PRIVATE)
    private val idle get() = prefs.getInt("grip_idle", 3).coerceIn(1, 10) / 10f
    private val held get() = prefs.getInt("grip_held", 8).coerceIn(1, 10) / 10f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        alpha = idle
    }

    private fun fade(target: Float, duration: Long) {
        animate().cancel()
        if (prefs.getBoolean("grip_fade", true)) {
            animate().alpha(target).setDuration(duration).start()
        } else {
            alpha = target
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val handled = super.dispatchTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (handled) {
                fade(held, 90L)
                if (prefs.getBoolean("grip_haptic", false)) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> fade(idle, 180L)
        }
        return handled
    }
}
