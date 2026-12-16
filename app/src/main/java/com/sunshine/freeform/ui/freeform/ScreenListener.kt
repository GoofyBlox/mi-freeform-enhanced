package com.sunshine.freeform.ui.freeform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

/**
 */
class ScreenListener(private val mContext: Context) {
    private val mScreenReceiver: ScreenBroadcastReceiver
    private var mScreenStateListener: ScreenStateListener? = null

    /**
     */
    private inner class ScreenBroadcastReceiver : BroadcastReceiver() {
        private var action: String? = null
        override fun onReceive(context: Context, intent: Intent) {
            action = intent.action
            if (Intent.ACTION_SCREEN_ON == action) {
                mScreenStateListener!!.onScreenOn()
            } else if (Intent.ACTION_SCREEN_OFF == action) {
                mScreenStateListener!!.onScreenOff()
            } else if (Intent.ACTION_USER_PRESENT == action) {
                mScreenStateListener!!.onUserPresent()
            }
        }
    }

    /**
     *
     * @param listener
     */
    fun begin(listener: ScreenStateListener?) {
        mScreenStateListener = listener
        registerListener()
    }

    /**
     */
    fun unregisterListener() {
        mContext.unregisterReceiver(mScreenReceiver)
    }

    /**
     */
    private fun registerListener() {
        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        filter.addAction(Intent.ACTION_USER_PRESENT)
        mContext.registerReceiver(mScreenReceiver, filter)
    }

    interface ScreenStateListener {

        fun onScreenOn()
        fun onScreenOff()
        fun onUserPresent()
    }

    init {
        mScreenReceiver = ScreenBroadcastReceiver()
    }
}