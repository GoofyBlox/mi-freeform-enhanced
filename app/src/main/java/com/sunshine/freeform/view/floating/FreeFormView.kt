package com.sunshine.freeform.view.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.util.DisplayMetrics
import android.util.Log
import android.view.*
import android.widget.LinearLayout
import android.widget.Toast
import androidx.cardview.widget.CardView
import com.sunshine.freeform.R
import com.sunshine.freeform.callback.OrientationChangedListener
import com.sunshine.freeform.MiFreeForm
import com.sunshine.freeform.utils.RemoteServiceUtils
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlin.math.*


/**
 * @author sunshine
 * @date 2022/1/6
 */
@DelicateCoroutinesApi
class FreeFormView(
    private val context: Context,
    val command: String,
    private val packageName: String
) {

    companion object {
        private const val TAG = "FreeFormView"

        private const val FREEFORM_DEFAULT_PROPORTION = 0.7f
        private const val FREEFORM_DEFAULT_PROPORTION_LANDSCAPE = 0.9f
        private const val FREEFORM_SUSPEND_HEIGHT = 192 * 3

        private const val BAR_WIDTH = 128
        private const val BAR_HEIGHT = 8
        private const val BAR_VIEW_HEIGHT = 96

        private const val BAR_DISTANCE = 48

        val orientationChangedListener = object : OrientationChangedListener {
            override fun onChanged(orientation: Int) {
                FreeFormHelper.onOrientationChanged()
            }
        }


        private const val CHANGE_LEFT = 0
        private const val CHANGE_RIGHT = 1
        private const val BACK = 2
        private const val CLOSE = 3
        private const val MAX = 4
        private const val MOVE = 5
        private const val DOUBLE = 6
        private var curEvent = -1

        const val DPI = "freeform_dpi"
        const val DEFAULT_DPI = 300


        private const val CAN_CLOSE = 300
        private const val CAN_MAX = 200

        private const val SUSPEND_DPI = 100
        private const val SUSPEND_DISTANCE = 50
    }

    private val viewModel = MiFreeForm.baseViewModel
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private lateinit var freeFormRootView: CardView
    private lateinit var virtualDisplay: VirtualDisplay
    private var displayId: Int = -1
    private var textureView: TextureView? = null
    private lateinit var displayManager: DisplayManager
    private val touchListener = TouchListener()
    private var dpi = DEFAULT_DPI
    private var suspendDPI = SUSPEND_DPI

    private var freeFormWidth = 0
    private var freeFormHeight = 0

    private var screenWidth = 0
    private var screenHeight = 0


    private var realScreenHeight = 0
    private var realScreenWidth = 0

    private val windowLayoutParams = WindowManager.LayoutParams()


    private var firstStart = true

    private var scale = 1.0f


    private var freeFormRotate = 0

    private var hasChanged = false


    private var isSuspend = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(displayId: Int) {


            if (freeFormRotate != virtualDisplay.display.rotation) {
                 freeFormRotate = virtualDisplay.display.rotation
                hasChanged = if (hasChanged) {
                    false
                } else {
                    onFreeFormRotationChanged()
                    true
                }
            }
        }

        override fun onDisplayAdded(displayId: Int) {

        }

        override fun onDisplayRemoved(displayId: Int) {

        }

    }

    //---------------bar--------------
    private lateinit var barLayout: LinearLayout
    private lateinit var barView: View
    private val barWindowLayoutParams = WindowManager.LayoutParams()
    private val myGestureListener = MyGestureListener(context.resources.configuration.orientation)
    private val gestureDetector = GestureDetector(context, myGestureListener)

    init {
        if (FreeFormHelper.hasFreeFormWindow(command)) {
            Toast.makeText(context, context.getString(R.string.already_show), Toast.LENGTH_SHORT).show()
        }else{
            if (MiFreeForm.baseViewModel.isRunning.value!!) {
                dpi = viewModel.getIntFromSP(DPI, DEFAULT_DPI)
                initView()
                initBar()
            } else {
                Toast.makeText(context, context.getString(R.string.shizuku_not_running), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun initView() {
        val rootLayout = LayoutInflater.from(context).inflate(R.layout.view_freeform_view, null, false)
        freeFormRootView = rootLayout.findViewById(R.id.freeform_root_view)

        initSize()
        initTextureView()

        windowLayoutParams.apply {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            width = freeFormWidth
            height = freeFormHeight

            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS// or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED// or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS//
            format = PixelFormat.RGBA_8888
            x =
                if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) (screenWidth - realScreenWidth) / 2
                else 0
        }

        try {
            windowManager.addView(freeFormRootView, windowLayoutParams)
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.show_overlay_fail), Toast.LENGTH_SHORT).show()
        }
    }

    private fun initSize() {
        val point = Point()
        val dm = DisplayMetrics()
        windowManager.defaultDisplay.getSize(point)
        windowManager.defaultDisplay.getMetrics(dm)

        var realWidth = 0
        var realHeight = 0

        if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            realWidth = max(point.x, point.y)
            realHeight = min(point.x, point.y)
            realScreenWidth = realWidth
            realScreenHeight = realHeight

            screenHeight = min(realHeight, realWidth / 9 * 16)
            screenWidth = screenHeight / 16 * 9
            freeFormHeight = (screenHeight * FREEFORM_DEFAULT_PROPORTION_LANDSCAPE).roundToInt()
            freeFormWidth = freeFormHeight / 16 * 9
        } else {
            realWidth = min(point.x, point.y)
            realHeight = max(point.x, point.y)
            realScreenWidth = realWidth
            realScreenHeight = realHeight

            screenHeight = min(realHeight, realWidth / 9 * 16)
            screenWidth = screenHeight / 16 * 9
            freeFormHeight = (screenHeight * FREEFORM_DEFAULT_PROPORTION).roundToInt()
            freeFormWidth = freeFormHeight / 16 * 9
        }


        if (command.contains("com.tencent.mobileqq")) {
            dpi = dm.densityDpi
            suspendDPI = dpi
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initTextureView() {

        displayManager = context.getSystemService(DisplayManager::class.java) as DisplayManager
        displayManager.registerDisplayListener(displayListener, null)

        virtualDisplay = displayManager.createVirtualDisplay(
            "mi-freeform-display-$this",
            freeFormWidth,
            freeFormHeight,
            dpi,
            null,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
        )
        displayId = virtualDisplay.display.displayId

        if (textureView == null) textureView = TextureView(context)
        textureView?.id = R.id.texture_view

        textureView?.setOnTouchListener(touchListener)


        textureView?.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {

            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {

            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                surface.release()
                return true
            }


            override fun onSurfaceTextureAvailable(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {

                virtualDisplay.surface = Surface(surface)

                if (firstStart) {
                    FreeFormHelper.freeFormViewSet.add(this@FreeFormView)
                    FreeFormHelper.displayIdStackSet.push(displayId)

                    if (MiFreeForm.baseViewModel.getControlService() != null && MiFreeForm.baseViewModel.getControlService()!!.execShell(command + displayId)) {
                        firstStart = false
                    } else {
                        Toast.makeText(context, "Launch failed. Check that the remote service is running and the app is installed and enabled.", Toast.LENGTH_SHORT).show()
                        destroy()
                    }
                }
            }
        }

        freeFormRootView.addView(textureView)
    }

    @SuppressLint("UseCompatLoadingForDrawables", "ClickableViewAccessibility")
    private fun initBar(){
        barView = View(context).apply {
            layoutParams = if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                ViewGroup.LayoutParams(BAR_HEIGHT, BAR_WIDTH)
            else ViewGroup.LayoutParams(BAR_WIDTH, BAR_HEIGHT)
            alpha = 0.5f
            background = context.getDrawable(R.drawable.corners_bg)
        }
        barLayout = LinearLayout(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            gravity = Gravity.CENTER
            addView(barView)
            id = R.id.bar_layout
            setOnTouchListener(touchListener)
            setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                true
            }
        }
        barWindowLayoutParams.apply {

            //type = if (showModel == 1) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY


            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS// or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED// or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS//
            format = PixelFormat.RGBA_8888
            if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = BAR_VIEW_HEIGHT
                height = freeFormHeight
                x = windowLayoutParams.x + freeFormWidth / 2 + BAR_DISTANCE
                y = 0
            } else {
                width = freeFormWidth
                height = BAR_VIEW_HEIGHT
                x = 0
                y = windowLayoutParams.y + freeFormHeight / 2 + BAR_DISTANCE
            }
        }
        windowManager.addView(barLayout, barWindowLayoutParams)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun updateTextureView() {

        freeFormRootView.removeView(textureView)

        textureView = TextureView(context)
        textureView?.id = R.id.texture_view
        textureView?.setOnTouchListener(touchListener)

        textureView?.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {

            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {

            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                surface.release()
                return true
            }

            override fun onSurfaceTextureAvailable(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {
                virtualDisplay.resize(freeFormWidth, freeFormHeight, if (isSuspend) suspendDPI else dpi)
                virtualDisplay.surface = Surface(surface)
            }
        }

        freeFormRootView.addView(textureView)
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    fun onOrientationChanged(){
        initSize()

        windowLayoutParams.apply {
            width = freeFormWidth
            height = freeFormHeight
            x =
                if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) (screenWidth - realScreenWidth) / 2
                else 0
            y = 0
        }
        updateTextureView()
        windowManager.updateViewLayout(freeFormRootView, windowLayoutParams)
        //----------------Bar----------------
        myGestureListener.setOrientation(context.resources.configuration.orientation)

        barView.layoutParams.apply {
            if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = BAR_HEIGHT
                height = BAR_WIDTH
            }
            else {
                width = BAR_WIDTH
                height = BAR_HEIGHT
            }
        }
        barWindowLayoutParams.apply {
            if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = BAR_VIEW_HEIGHT
                height = freeFormHeight
                x = windowLayoutParams.x + freeFormWidth / 2 + BAR_DISTANCE
                y = 0
            } else {
                width = freeFormWidth
                height = BAR_VIEW_HEIGHT
                x = 0
                y = windowLayoutParams.y + freeFormHeight / 2 + BAR_DISTANCE
            }
        }
        windowManager.updateViewLayout(barLayout, barWindowLayoutParams)

        if (isSuspend) toSuspend()
    }

    private fun onFreeFormRotationChanged() {

        val temp = freeFormWidth
        freeFormWidth = freeFormHeight
        freeFormHeight = temp

        virtualDisplay.resize(freeFormWidth, freeFormHeight, if (isSuspend) suspendDPI else dpi)

        windowLayoutParams.apply {
            width = freeFormWidth
            height = freeFormHeight
            x =
                if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) (screenWidth - realScreenWidth) / 2
                else 0
            y = 0
        }
        windowManager.updateViewLayout(freeFormRootView, windowLayoutParams)
        //----------------Bar----------------
        barView.layoutParams.apply {
            if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = BAR_HEIGHT
                height = BAR_WIDTH
            }
            else {
                width = BAR_WIDTH
                height = BAR_HEIGHT
            }
        }
        barWindowLayoutParams.apply {
            if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = BAR_VIEW_HEIGHT
                height = freeFormHeight
                x = windowLayoutParams.x + freeFormWidth / 2 + BAR_DISTANCE
                y = 0
            } else {
                width = freeFormWidth
                height = BAR_VIEW_HEIGHT
                x = 0
                y = windowLayoutParams.y + freeFormHeight / 2 + BAR_DISTANCE
            }
        }
        windowManager.updateViewLayout(barLayout, barWindowLayoutParams)
    }

    private fun toSuspend() {
        val freeFormRotation = if (freeFormWidth > freeFormHeight) 1 else 0
        if (freeFormRotation == 0) {
            freeFormHeight = FREEFORM_SUSPEND_HEIGHT
            freeFormWidth = freeFormHeight / 16 * 9
        } else {
            freeFormWidth = FREEFORM_SUSPEND_HEIGHT
            freeFormHeight = freeFormWidth / 16 * 9
        }

        updateTextureView()
        windowManager.updateViewLayout(
            freeFormRootView,
            windowLayoutParams.apply {
                width = freeFormWidth
                height = freeFormHeight
                x = (realScreenWidth - freeFormWidth) / 2 - SUSPEND_DISTANCE
                y = (freeFormHeight - realScreenHeight) / 2 + SUSPEND_DISTANCE
            })
        barLayout.visibility = View.GONE
    }

    private fun destroy() {
        windowManager.removeViewImmediate(freeFormRootView)
        virtualDisplay.surface?.release()
        virtualDisplay.release()

        FreeFormHelper.freeFormViewSet.remove(this)
        FreeFormHelper.displayIdStackSet.pop()

        //----------------Bar----------------
        windowManager.removeViewImmediate(barLayout)
    }

    inner class TouchListener : View.OnTouchListener {
        private var touchX = 0.0f
        private var touchY = 0.0f
        private var downX = 0.0f
        private var downY = 0.0f

        private var canClose = false
        private var canMax = false


        private var nowStatus = -1

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View?, event: MotionEvent?): Boolean {

            if (isSuspend) {
                isSuspend = false
                barLayout.visibility = View.VISIBLE

                onOrientationChanged()
            } else {
                when(v?.id) {
                    R.id.texture_view -> {
                        RemoteServiceUtils.remoteInjectMotionEvent(event, displayId, scale)
                    }

                    R.id.bar_layout-> {
                        gestureDetector.onTouchEvent(event)
                        when(event?.action) {
                            MotionEvent.ACTION_DOWN -> {
                                touchX = event.rawX
                                touchY = event.rawY
                                downX = event.rawX
                                downY = event.rawY
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val nowX = event.rawX
                                val nowY = event.rawY
                                val movedX = nowX - touchX
                                val movedY = nowY - touchY
                                touchX = nowX
                                touchY = nowY


                                if (nowStatus != -1) curEvent = nowStatus

                                when(curEvent) {
                                    CLOSE -> {
                                        nowStatus = CLOSE

                                        if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                            canClose = if (downX - nowX > CAN_CLOSE) {
                                                if (!canClose) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                true
                                            } else {

                                                false
                                            }
                                            windowManager.updateViewLayout(
                                                freeFormRootView.apply {
                                                    alpha = max(1.0f - (downX - nowX) *1.0f / CAN_CLOSE, 0.5f)
                                                },
                                                windowLayoutParams)
                                        } else {
                                            canClose = if (downY - nowY > CAN_CLOSE) {
                                                if (!canClose) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                true
                                            } else {
                                                false
                                            }
                                            windowManager.updateViewLayout(
                                                freeFormRootView.apply {
                                                    alpha = max(1.0f - (downY - nowY) *1.0f / CAN_CLOSE, 0.5f)
                                                },
                                                windowLayoutParams)
                                        }
                                    }
                                    MAX -> {
                                        nowStatus = MAX

                                        canMax = if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                            if (nowX - downX > CAN_MAX) {
                                                if (!canMax) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                true
                                            } else {
                                                false
                                            }
                                        } else {
                                            if (nowY - downY > CAN_MAX) {
                                                if (!canMax) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                    }
                                    CHANGE_LEFT, CHANGE_RIGHT -> {
                                        nowStatus = curEvent


                                        val freeFormRotation = if (freeFormWidth > freeFormHeight) 1 else 0

                                        if (context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
                                            if (curEvent == CHANGE_LEFT) freeFormWidth += movedX.roundToInt()
                                            else freeFormWidth -= movedX.roundToInt()

                                            if (freeFormRotation == 0) {
                                                freeFormWidth = min(max(screenWidth / 2, freeFormWidth), screenWidth / 4 * 3)
                                                freeFormHeight = freeFormWidth / 9 * 16
                                            } else {
                                                freeFormWidth = min(max(screenWidth / 2, freeFormWidth), screenWidth)
                                                freeFormHeight = freeFormWidth / 16 * 9
                                            }

                                            windowManager.updateViewLayout(
                                                freeFormRootView,
                                                windowLayoutParams.apply {
                                                    width = freeFormWidth
                                                    height = freeFormHeight
                                                }
                                            )

                                            barWindowLayoutParams.apply {
                                                if (context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                                    width = BAR_VIEW_HEIGHT
                                                    height = freeFormHeight
                                                    x = windowLayoutParams.x + freeFormWidth / 2 + BAR_DISTANCE
                                                    y = windowLayoutParams.y
                                                } else {
                                                    width = freeFormWidth
                                                    height = BAR_VIEW_HEIGHT
                                                    x = windowLayoutParams.x
                                                    y = windowLayoutParams.y + freeFormHeight / 2 + BAR_DISTANCE
                                                }
                                            }

                                            //virtualDisplay.resize(freeFormWidth, freeFormHeight, DPI)
                                            windowManager.updateViewLayout(barLayout, barWindowLayoutParams)
                                        }
                                    }
                                    MOVE -> {
                                        windowLayoutParams.apply {
                                            x = windowLayoutParams.x + movedX.roundToInt()
                                            y = windowLayoutParams.y + movedY.roundToInt()
                                        }
                                        barWindowLayoutParams.apply {
                                            x = barWindowLayoutParams.x + movedX.roundToInt()
                                            y = barWindowLayoutParams.y + movedY.roundToInt()
                                        }
                                        windowManager.updateViewLayout(freeFormRootView, windowLayoutParams)
                                        windowManager.updateViewLayout(barLayout, barWindowLayoutParams)
                                    }
                                }
                            }
                            MotionEvent.ACTION_UP -> {
                                when(curEvent) {
                                    CLOSE -> {
                                        if (canClose) destroy()
                                        else {
                                            windowManager.updateViewLayout(
                                                freeFormRootView.apply {
                                                    alpha = 1.0f
                                                },
                                                windowLayoutParams)
                                        }
                                    }
                                    MAX -> {
                                        if (canMax) {
                                            destroy()
                                            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                                            intent!!.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                            context.startActivity(intent)
                                        }
                                    }
                                    CHANGE_LEFT, CHANGE_RIGHT -> {
                                        if (context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {

                                            updateTextureView()
                                            windowManager.updateViewLayout(
                                                freeFormRootView,
                                                windowLayoutParams.apply {
                                                    width = freeFormWidth
                                                    height = freeFormHeight
                                                })
                                        }
                                    }
                                    BACK -> {
                                        RemoteServiceUtils.remotePressBack(displayId)
                                    }
                                    MOVE -> {

                                    }
                                    DOUBLE -> {

                                        isSuspend = true
                                        toSuspend()
                                    }
                                }
                                nowStatus = -1
                                curEvent = -1
                            }

                        }

                        return false
                    }
                }
            }
            return true
        }
    }

    inner class MyGestureListener(o: Int) : GestureDetector.SimpleOnGestureListener() {

        private var orientation = o

        fun setOrientation(orientation: Int) {
            this.orientation = orientation
        }

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            return super.onSingleTapUp(e)
        }

        override fun onLongPress(e: MotionEvent) {
            curEvent = MOVE
        }

        override fun onScroll(
            e1: MotionEvent,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            val velocity =
                sqrt(velocityX.toDouble().pow(2.0) + velocityY.toDouble().pow(2.0))
                    .toFloat()
            val x1 = e1.x
            val y1 = e1.y
            val x2 = e2.x
            val y2 = e2.y
            val distanceX = x2 - x1
            val distanceY = y2 - y1
            val distance =
                sqrt((y2 - y1).toDouble().pow(2.0) + (x2 - x1).toDouble().pow(2.0))
                    .toInt()
            if (distance < 80) {
                return true
            }
            if (distanceX > 0) {
                val y3 = distanceX * tan(22.5 * Math.PI / 180)
                val y4 = distanceX * tan((45 + 22.5) * Math.PI / 180)
                val absY = abs(distanceY).toDouble()
                when {
                    absY < y3 -> {
                        curEvent = if (orientation == Configuration.ORIENTATION_LANDSCAPE) MAX
                        else BACK
                    }
                    absY < y4 -> {
                        curEvent = if (distanceY > 0) {
                            CHANGE_LEFT
                        } else {
                            CHANGE_RIGHT
                        }
                    }
                    else -> {
                        curEvent = if (distanceY > 0) {
                            if (orientation == Configuration.ORIENTATION_LANDSCAPE) BACK
                            else MAX
                        } else {
                            if (orientation == Configuration.ORIENTATION_LANDSCAPE) BACK
                            else CLOSE
                        }
                    }
                }
            } else {
                val y3 = abs(distanceX * tan(22.5 * Math.PI / 180))
                val y4 = abs(distanceX * tan((45 + 22.5) * Math.PI / 180))
                val absY = abs(distanceY).toDouble()
                when {
                    absY < y3 -> {
                        curEvent = if (orientation == Configuration.ORIENTATION_LANDSCAPE) CLOSE
                        else BACK
                    }
                    absY < y4 -> {
                        curEvent = if (distanceY > 0) {
                            CHANGE_RIGHT
                        } else {
                            CHANGE_LEFT
                        }
                    }
                    else -> {
                        curEvent = if (distanceY > 0) {
                            if (orientation == Configuration.ORIENTATION_LANDSCAPE) BACK
                            else MAX
                        } else {
                            if (orientation == Configuration.ORIENTATION_LANDSCAPE) BACK
                            else CLOSE
                        }
                    }
                }
            }
            return true
        }

        override fun onFling(
            e1: MotionEvent,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            return super.onFling(e1, e2, velocityX, velocityY)
        }

        override fun onShowPress(e: MotionEvent) {
            super.onShowPress(e)
        }

        override fun onDown(e: MotionEvent): Boolean {
            return e.pointerCount == 1
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            curEvent = DOUBLE
            return super.onDoubleTap(e)
        }

        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            return super.onDoubleTapEvent(e)
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            return super.onSingleTapConfirmed(e)
        }

        override fun onContextClick(e: MotionEvent): Boolean {
            return super.onContextClick(e)
        }
    }

}