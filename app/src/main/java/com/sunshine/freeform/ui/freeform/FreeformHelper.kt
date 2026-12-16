package com.sunshine.freeform.ui.freeform

import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import com.sunshine.freeform.app.MiFreeform
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * @date 2022/8/22
 * @author sunshine0523
 */
object FreeformHelper {

    const val PORTRAIT_HEIGHT = 1200
    const val LANDSCAPE_HEIGHT = 800


    const val PORTRAIT_DPI = 500
    const val LANDSCAPE_DPI = 500


    private val freeformStackSet = StackSet()

    private val miniFreeformStackSet = StackSet()


    private val freeformPackageSet = HashSet<String>()
    private val miniFreeformPackageSet = HashSet<String>()

    fun getDefaultHeight(context: Context): Int {
        return getDefaultHeight(context, (context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY))
    }

    fun getDefaultHeight(context: Context, defaultDisplay: Display): Int {
        return getDefaultHeight(context, defaultDisplay, 10f / 16f)
    }

    /**
     */
    fun getDefaultHeight(context: Context, defaultDisplay: Display, widthHeightRadio: Float): Int {
        val screenWidth = min(context.resources.displayMetrics.heightPixels, context.resources.displayMetrics.widthPixels)
        val rotation = defaultDisplay.rotation
        return if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180) (screenWidth / widthHeightRadio).roundToInt() else screenWidth
    }

    fun getDefaultDpi(context: Context): Int {
        val sp = context.getSharedPreferences(MiFreeform.APP_SETTINGS_NAME, Context.MODE_PRIVATE)
        val orientation = context.resources.configuration.orientation
        val freeformHeight = getDefaultHeight(context)
        val screenDpi = context.resources.displayMetrics.densityDpi
        val screenHeight = context.resources.displayMetrics.heightPixels
        return if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            (screenHeight * sp.getInt("freeform_landscape_dpi", 75) / 100.0f / freeformHeight * screenDpi).roundToInt()
        } else {

            (screenHeight * sp.getInt("freeform_dpi", 75) / 100.0f / freeformHeight * screenDpi).roundToInt()
        }
    }

    fun getScreenDpi(context: Context): Int {
        return context.resources.displayMetrics.densityDpi
    }

    /**
     * @see Surface.ROTATION_0
     * @return orientation
     */
    fun screenIsPortrait(rotation: Int): Boolean {
        return rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180
    }

    /**
     */
    fun isShowingFirst(freeformView: FreeformViewAbs): Boolean {
        return freeformStackSet.peek() == freeformView
    }

    fun addFreeformToSet(freeformView: FreeformViewAbs) {
        freeformStackSet.push(freeformView)
        freeformPackageSet.add("${freeformView.config.packageName}/${freeformView.config.userId}")
    }

    fun removeFreeformFromSet(freeformView: FreeformViewAbs) {
        freeformStackSet.remove(freeformView)
        freeformPackageSet.remove("${freeformView.config.packageName}/${freeformView.config.userId}")
    }

    fun addMiniFreeformToSet(freeformView: FreeformViewAbs) {
        miniFreeformStackSet.push(freeformView)
        miniFreeformPackageSet.add("${freeformView.config.packageName}/${freeformView.config.userId}")
    }

    fun removeMiniFreeformFromSet(freeformView: FreeformViewAbs) {
        miniFreeformStackSet.remove(freeformView)
        miniFreeformPackageSet.remove("${freeformView.config.packageName}/${freeformView.config.userId}")
    }

    fun getFreeformStackSet(): StackSet {
        return freeformStackSet
    }

    fun getMiniFreeformStackSet(): StackSet {
        return miniFreeformStackSet
    }


    fun isAppInFreeform(packageName: String, userId: Int): Boolean {
        return freeformPackageSet.contains("$packageName/$userId")
    }

    fun isAppInMiniFreeform(packageName: String, userId: Int): Boolean {
        return miniFreeformPackageSet.contains("$packageName/$userId")
    }
}