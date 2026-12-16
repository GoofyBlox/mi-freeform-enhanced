package com.sunshine.freeform.ui.guide

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.input.IInputManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.*
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.sunshine.freeform.R
import com.sunshine.freeform.app.MiFreeform
import com.sunshine.freeform.bean.MotionEventBean
import com.sunshine.freeform.databinding.ViewFreeformBinding
import com.sunshine.freeform.ui.freeform.*
import kotlinx.coroutines.*
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class FreeformStudyViewNew(
    override val config: FreeformConfig,
    private val context: Context,
    private val callback: Callback
) : FreeformViewAbs(config), View.OnTouchListener {

    private val windowManager: WindowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val displayManager: DisplayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var activityTaskManager: IActivityTaskManager? = null
    private var activityManager: IActivityManager? = null
    private var inputManager: IInputManager? = null
    private var iWindowManager: IWindowManager? = null

    //ViewModel
    private val viewModel = FreeformViewModel(context)

    private val scope = MainScope()


    private val defaultDisplay: Display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)


    private lateinit var binding: ViewFreeformBinding


    private var firstInit = true


    private var isDestroy = false


    private var isBackstage = false


    private var taskId = -1


    private val windowLayoutParams = WindowManager.LayoutParams()


    private lateinit var virtualDisplay: VirtualDisplay


    private var screenRotation = defaultDisplay.rotation

    private var virtualDisplayRotation = VIRTUAL_DISPLAY_ROTATION_PORTRAIT


    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}

        override fun onDisplayRemoved(displayId: Int) {}

        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                val tempScreenRotation = defaultDisplay.rotation
                if (tempScreenRotation != screenRotation) {
                    screenRotation = tempScreenRotation
                    onScreenOrientationChanged()
                }
            }
        }
    }

    private val screenListener = ScreenListener(context)


    private var realScreenWidth = 0
    private var realScreenHeight = 0


    private var freeformScreenHeight = 0
    private var freeformScreenWidth = 0


    private var freeformHeight = 0
    private var freeformWidth = 0


    private var maxFreeformScreenSize = 0


    private var scale: Float = 0f

    private val leftGestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (canClose) {
                callback.onCloseClick()
            }
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            if (canToFullScreen) {callback.onToFullClick()}
        }
    })

    private val rightGestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (canBack) {callback.onBackClick()}
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            if (canToBackStage) {callback.onToBackStageClick()}
        }
    })


    private val middleGestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (config.manualAdjustFreeformRotation) {
                virtualDisplayRotation = if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
                    VIRTUAL_DISPLAY_ROTATION_LANDSCAPE
                } else {
                    VIRTUAL_DISPLAY_ROTATION_PORTRAIT
                }
                onFreeFormRotationChanged()
            }
            return false
        }
    })

    private val hangUpTipSize = context.resources.getDimension(R.dimen.hang_up_tip_size)

    private var isHangUp = false

    private val hangUpPosition = BooleanArray(2)

    @RequiresApi(Build.VERSION_CODES.Q)
    private val taskStackListener = object : TaskStackListener() {
        override fun onTaskRemovalStarted(taskInfo: ActivityManager.RunningTaskInfo) {
            if (taskInfo.taskId == taskId) {
                GlobalScope.launch(Dispatchers.Main) {
                    destroy()
                }
            }
        }

        override fun onTaskDisplayChanged(tId: Int, newDisplayId: Int) {
            if (taskId == -1 && newDisplayId == virtualDisplay.display.displayId) taskId = tId

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (config.useSuiRefuseToFullScreen && !isDestroy && tId == taskId && newDisplayId == Display.DEFAULT_DISPLAY) {
                    activityTaskManager?.moveRootTaskToDisplay(tId, virtualDisplay.display.displayId)
                }
            }
        }

        override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
            try {
                val userId = taskInfo::class.java.getField("userId").get(taskInfo)
                if (taskInfo.baseActivity!!.packageName == config.packageName && userId == config.userId) {
                    taskId = taskInfo.taskId
                }
            } catch (e: Exception) { }
        }

        override fun onTaskRequestedOrientationChanged(tId: Int, requestedOrientation: Int) {

            var tempRotation = requestedOrientation
            if (tempRotation != VIRTUAL_DISPLAY_ROTATION_PORTRAIT && tempRotation != VIRTUAL_DISPLAY_ROTATION_LANDSCAPE) tempRotation = VIRTUAL_DISPLAY_ROTATION_PORTRAIT
            if (taskId == tId && tempRotation != virtualDisplayRotation) {
                virtualDisplayRotation = tempRotation
                GlobalScope.launch(Dispatchers.Main) {
                    onFreeFormRotationChanged()
                }
            }
        }


        override fun onActivityRequestedOrientationChanged(tId: Int, requestedOrientation: Int) {
            var tempRotation = requestedOrientation
            if (tempRotation != VIRTUAL_DISPLAY_ROTATION_PORTRAIT && tempRotation != VIRTUAL_DISPLAY_ROTATION_LANDSCAPE) tempRotation = VIRTUAL_DISPLAY_ROTATION_PORTRAIT
            if (taskId == tId && tempRotation != virtualDisplayRotation) {
                virtualDisplayRotation = tempRotation
                GlobalScope.launch(Dispatchers.Main) {
                    onFreeFormRotationChanged()
                }
            }
        }
    }


    private var canMove = false
    private var canClose = false
    private var canBack = false
    private var canToBackStage = false
    private var canToFullScreen = false
    private var canScale = false

    private var initSuccess = false

    fun setCanMove() {
        canMove = true
        canClose = false
        canBack = false
        canToBackStage = false
        canToFullScreen = false
        canScale = false
    }

    fun setCanClose() {
        canMove = false
        canClose = true
        canBack = false
        canToBackStage = false
        canToFullScreen = false
        canScale = false
    }

    fun setCanBack() {
        canMove = false
        canClose = false
        canBack = true
        canToBackStage = false
        canToFullScreen = false
        canScale = false
    }

    fun setCanToBackStage() {
        canMove = false
        canClose = false
        canBack = false
        canToBackStage = true
        canToFullScreen = false
        canScale = false
    }

    fun setCanToFullScreen() {
        canMove = false
        canClose = false
        canBack = false
        canToBackStage = false
        canToFullScreen = true
        canScale = false
    }

    fun setCanScale() {
        canMove = false
        canClose = false
        canBack = false
        canToBackStage = false
        canToFullScreen = false
        canScale = true

        binding.leftScale.setBackgroundColor(context.resources.getColor(R.color.warn_color))
        binding.rightScale.setBackgroundColor(context.resources.getColor(R.color.warn_color))
    }

    @SuppressLint("ClickableViewAccessibility")
    fun setGuideSuccess() {
        binding.bottomBar.leftView.setOnTouchListener(null)
        binding.bottomBar.leftView.setOnClickListener {
            destroy()
            callback.onSuccess()
        }
    }

    private fun initSystemService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setDisplayIdMethod = MotionEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
        }
        try {
            activityTaskManager = IActivityTaskManager.Stub.asInterface(ShizukuBinderWrapper(SystemServiceHelper.getSystemService("activity_task")))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                activityTaskManager?.registerTaskStackListener(taskStackListener)
            }
            activityManager = IActivityManager.Stub.asInterface(ShizukuBinderWrapper(SystemServiceHelper.getSystemService("activity")))
        }catch (e: Exception) {}
        try {
            inputManager = IInputManager.Stub.asInterface(ShizukuBinderWrapper(SystemServiceHelper.getSystemService("input")))
        }catch (e: Exception) {}
        try {
            iWindowManager = IWindowManager.Stub.asInterface(ShizukuBinderWrapper(SystemServiceHelper.getSystemService("window")))
        } catch (e: Exception) {}
    }

    private fun initConfig() {
        config.maxHeight = FreeformHelper.getDefaultHeight(context, defaultDisplay, config.widthHeightRatio)
        //config.widthHeightRatio = ...

        realScreenWidth = context.resources.displayMetrics.widthPixels
        realScreenHeight = context.resources.displayMetrics.heightPixels

        freeformScreenHeight = FreeformHelper.getDefaultHeight(context, defaultDisplay, config.widthHeightRatio)
        freeformScreenWidth = (freeformScreenHeight * config.widthHeightRatio).roundToInt()

        freeformHeight = if (FreeformHelper.screenIsPortrait(screenRotation)) (config.maxHeight * 0.75).roundToInt() else (config.maxHeight * 0.8).roundToInt()
        freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

        maxFreeformScreenSize = freeformScreenHeight

        scale = freeformHeight / maxFreeformScreenSize.toFloat()

        config.freeformDpi = FreeformHelper.getScreenDpi(context)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initView() {
        binding = ViewFreeformBinding.bind(LayoutInflater.from(context).inflate(R.layout.view_freeform, null, false))

        binding.bottomBar.leftView.setOnTouchListener(this)
        binding.bottomBar.middleView.setOnTouchListener(this)
        binding.bottomBar.rightView.setOnTouchListener(this)
        binding.leftScale.setOnTouchListener(this)
        binding.rightScale.setOnTouchListener(this)
        binding.textureView.setOnTouchListener(this)
        binding.textureView.alpha = 0f

        initDisplay()
    }

    private fun initDisplay() {
        try {
            virtualDisplay = displayManager.createVirtualDisplay(
                "MiFreeform@${config.packageName}@${config.userId}",
                freeformScreenWidth,
                freeformScreenHeight,
                config.freeformDpi,
                null,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
            )
            initSuccess = true
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.create_display_fail), Toast.LENGTH_SHORT).show()
            return
        }

        var beforeScreenX = windowLayoutParams.x

        screenListener.begin(object : ScreenListener.ScreenStateListener {
            override fun onScreenOn() {}


            override fun onScreenOff() {


                if (!isBackstage) {
                    beforeScreenX = windowLayoutParams.x
                    windowManager.updateViewLayout(binding.root, windowLayoutParams.apply {
                        x = -realScreenWidth * 2
                    })
                }
            }


            override fun onUserPresent() {

                if (!isBackstage) {
                    windowManager.updateViewLayout(binding.root, windowLayoutParams.apply {
                        x = beforeScreenX
                    })
                }
            }
        })

        initOrientationChangedListener()
        initTextureViewListener()
    }

    private fun initOrientationChangedListener() {
        displayManager.registerDisplayListener(displayListener, null)
    }

    private fun initTextureViewListener() {

        var updateFrameCount = 0
        var initFinish = false

        binding.textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {
                surface.setDefaultBufferSize(freeformScreenWidth, freeformScreenHeight)
                virtualDisplay.surface = Surface(surface)

                if (firstInit) {
                    if (MiFreeform.me?.getControlService()?.execShell("am start -n ${config.packageName}/${config.activityName} --user ${config.userId} --display ${virtualDisplay.display.displayId}", false) == true) {
                        FreeformHelper.addFreeformToSet(this@FreeformStudyViewNew)
                        firstInit = false
                    }

                    else {
                        destroy()
                    }
                }
            }

            override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int
            ) {
                surface.setDefaultBufferSize(freeformScreenWidth, freeformScreenHeight)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                if (!initFinish) {
                    ++updateFrameCount
                    if (updateFrameCount > 2) {
                        binding.lottieView.cancelAnimation()
                        binding.lottieView.animate().alpha(0f).setDuration(200).start()
                        binding.textureView.animate().alpha(1f).setDuration(200).start()
                        initFinish = true
                    }
                }
            }
        }
    }

    fun showWindow() {
        if (MiFreeform.me?.getControlService() != null) {
            if (initSuccess) {
                if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
                    windowLayoutParams.apply {
                        width = freeformWidth + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                        height = freeformHeight + context.resources.getDimension(R.dimen.top_bar_height).toInt() + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
                    }
                } else {
                    windowLayoutParams.apply {
                        width = freeformHeight  + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                        height = freeformWidth + context.resources.getDimension(R.dimen.top_bar_height).toInt() + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
                    }
                }
                windowLayoutParams.apply {
                    type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                    flags =
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
                    format = PixelFormat.RGBA_8888
                    windowAnimations = android.R.style.Animation_Dialog
                }

                setWindowNoUpdateAnimation()


                if (config.rememberPosition) {
                    windowLayoutParams.apply {
                        x = config.rememberX
                        y = config.rememberY
                    }
                } else {

                    if (screenRotation == Surface.ROTATION_90 || screenRotation == Surface.ROTATION_270) {
                        windowLayoutParams.apply {
                            x = (width - realScreenWidth) / 2

                            y = 0
                        }
                    }
                }

                try {
                    windowManager.addView(binding.root, windowLayoutParams)
                } catch (e: Exception) {
                    try {
                        windowManager.removeViewImmediate(binding.root)
                    } catch (e: Exception) {}

                    if (Settings.canDrawOverlays(context)) {
                        windowManager.addView(binding.root, windowLayoutParams.apply {
                            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        })
                    } else {
                        destroy()
                        try {
                            Toast.makeText(context, context.getString(R.string.request_overlay_permission), Toast.LENGTH_LONG).show()
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(
                                intent
                            )
                        } catch (e: Exception) {
                            Toast.makeText(context, context.getString(R.string.request_overlay_permission_fail), Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
        else {
            Toast.makeText(context, context.getString(R.string.service_not_running), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     */
    private fun setWindowNoUpdateAnimation() {
        val classname = "android.view.WindowManager\$LayoutParams"
        try {
            val layoutParamsClass: Class<*> = Class.forName(classname)
            val privateFlags: Field = layoutParamsClass.getField("privateFlags")
            val noAnim: Field = layoutParamsClass.getField("PRIVATE_FLAG_NO_MOVE_ANIMATION")
            var privateFlagsValue: Int = privateFlags.getInt(windowLayoutParams)
            val noAnimFlag: Int = noAnim.getInt(windowLayoutParams)
            privateFlagsValue = privateFlagsValue or noAnimFlag
            privateFlags.setInt(windowLayoutParams, privateFlagsValue)
        } catch (e: Exception) { }
    }

    private fun setWindowEnableUpdateAnimation() {
        val classname = "android.view.WindowManager\$LayoutParams"
        try {
            val layoutParamsClass: Class<*> = Class.forName(classname)
            val privateFlags: Field = layoutParamsClass.getField("privateFlags")
            val noAnim: Field = layoutParamsClass.getField("PRIVATE_FLAG_NO_MOVE_ANIMATION")
            var privateFlagsValue: Int = privateFlags.getInt(windowLayoutParams)
            val noAnimFlag: Int = noAnim.getInt(windowLayoutParams)
            privateFlagsValue = privateFlagsValue and noAnimFlag.inv()
            privateFlags.setInt(windowLayoutParams, privateFlagsValue)
        } catch (e: Exception) { }
    }

    private fun onFreeFormRotationChanged() {
        val tempHeight = max(freeformScreenHeight, freeformScreenWidth)
        val tempWidth = min(freeformScreenHeight, freeformScreenWidth)

        maxFreeformScreenSize = tempHeight

        if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
            freeformScreenHeight = tempHeight
            freeformScreenWidth = tempWidth
        } else {
            freeformScreenHeight = tempWidth
            freeformScreenWidth = tempHeight



            if (FreeformHelper.screenIsPortrait(screenRotation)) {
                if (freeformHeight > realScreenWidth) {
                    freeformHeight = realScreenWidth
                    freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()
                    scale = freeformHeight / maxFreeformScreenSize.toFloat()
                }
            }
        }

        resizeVirtualDisplay()
        updateWindowSize(false)
    }

    private fun onScreenOrientationChanged() {
        if (screenRotation == Surface.ROTATION_0 || screenRotation == Surface.ROTATION_180) {
            realScreenHeight = max(context.resources.displayMetrics.widthPixels, context.resources.displayMetrics.heightPixels)
            realScreenWidth = min(context.resources.displayMetrics.widthPixels, context.resources.displayMetrics.heightPixels)
        } else {
            realScreenWidth = max(context.resources.displayMetrics.widthPixels, context.resources.displayMetrics.heightPixels)
            realScreenHeight = min(context.resources.displayMetrics.widthPixels, context.resources.displayMetrics.heightPixels)
        }

        config.maxHeight = FreeformHelper.getDefaultHeight(context, defaultDisplay, config.widthHeightRatio)
        maxFreeformScreenSize = config.maxHeight
        freeformHeight = if (FreeformHelper.screenIsPortrait(defaultDisplay.rotation)) (config.maxHeight * 0.75).roundToInt() else (config.maxHeight * 0.8).roundToInt()
        freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

        if (config.changeDpi && config.packageName != QQ) {
            config.freeformDpi = FreeformHelper.getScreenDpi(context) +
                    if (screenRotation == Surface.ROTATION_0 || screenRotation == Surface.ROTATION_180) viewModel.getIntSp("freeform_dpi_portrait", 0)
                    else viewModel.getIntSp("freeform_dpi_landscape", 0)
            resizeVirtualDisplay()
        }

        windowLayoutParams.apply {
            x = 0
            y = 0
        }

        updateWindowSize(true)

        if (isHangUp) toHangUp()
    }

    private fun resizeVirtualDisplay() {
        virtualDisplay.resize(
            freeformScreenWidth,
            freeformScreenHeight,
            config.freeformDpi
        )
    }

    private fun updateWindowSize(orientationChanged: Boolean) {
        scale = freeformHeight / maxFreeformScreenSize.toFloat()
        if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
            windowLayoutParams.apply {
                width = freeformWidth + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                height = freeformHeight + context.resources.getDimension(R.dimen.top_bar_height).toInt() + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
            }
        } else {
            windowLayoutParams.apply {
                width = freeformHeight + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                height = freeformWidth + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
            }
        }

        if (orientationChanged) {

            if (screenRotation == Surface.ROTATION_90 || screenRotation == Surface.ROTATION_270) {
                windowLayoutParams.apply {
                    x = (width - realScreenWidth) / 2
                }
            }
        }


        if (!isBackstage) {
            windowManager.updateViewLayout(
                binding.root,
                windowLayoutParams
            )
        }
    }

    override fun toScreenCenter() {

    }

    override fun moveToFirst() {
        windowManager.removeViewImmediate(binding.root)
        windowManager.addView(binding.root, windowLayoutParams)
        FreeformHelper.addFreeformToSet(this)
    }

    /**
     */
    private fun toBackstage() {
        windowManager.removeViewImmediate(binding.root)
        FreeformHelper.removeFreeformFromSet(this)
        FreeformHelper.addMiniFreeformToSet(this)
        isBackstage = true
    }

    /**
     */
    override fun fromBackstage() {
        windowManager.addView(binding.root, windowLayoutParams)
        FreeformHelper.removeMiniFreeformFromSet(this)
        FreeformHelper.addFreeformToSet(this)
        isBackstage = false
    }

    /**
     */
    private fun moveTaskToDefaultDisplay() {
        isDestroy = true
//        if (activityTaskManager != null) {
//            activityTaskManager!!.moveRootTaskToDisplay(taskId, 0)
//        } else {
//            MiFreeform.miFreeformViewModel.getControlService()?.moveStack(virtualDisplay.display.displayId)
//        }
        if (MiFreeform.me?.getControlService()?.moveStack(virtualDisplay.display.displayId) != true) {
            MiFreeform.me?.getControlService()?.execShell("am start -n ${config.packageName}/${config.activityName} --user ${config.userId} --display 0", false)
        }
        destroy()
    }

    /**
     */
    private fun notifyWindowScale() {
        binding.root.scaleX = 1f
        binding.root.scaleY = 1f
        scale = freeformHeight / maxFreeformScreenSize.toFloat()
        updateWindowSize(false)
    }


    private var lastX = -1f
    private var lastY = -1f

    private var touchId = -1
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (FreeformHelper.isShowingFirst(this)) {
                    handleDownEvent(v, event)
                } else {

                    moveToFirst()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                handleMoveEvent(v, event)
            }
            MotionEvent.ACTION_UP -> {
                handleUpEvent(v, event)
            }
        }
        return true
    }

    private fun handleDownEvent(v: View, event: MotionEvent) {
        if (touchId == -1) touchId = v.id

        lastX = event.rawX
        lastY = event.rawY
        when(v.id) {
            R.id.textureView -> {
                if (touchId == R.id.textureView) handleTouch(event)
            }

            R.id.leftView -> {
                if (touchId == R.id.leftView) leftGestureDetector.onTouchEvent(event)
            }
            R.id.middleView -> {
                middleGestureDetector.onTouchEvent(event)
            }

            R.id.rightView -> {
                if (touchId == R.id.rightView) rightGestureDetector.onTouchEvent(event)
            }

            R.id.leftScale, R.id.rightScale -> {
                beforeScaleHeight = freeformHeight
            }
        }
    }

    private fun handleMoveEvent(v: View, event: MotionEvent) {
        when(v.id) {
            R.id.textureView -> {
                if (touchId == R.id.textureView) handleTouch(event)
            }

            R.id.leftView -> {
                if (touchId == R.id.leftView) leftGestureDetector.onTouchEvent(event)
            }
            R.id.rightView -> {
                if (touchId == R.id.rightView) rightGestureDetector.onTouchEvent(event)
            }
            R.id.middleView -> {
                if (touchId == R.id.middleView) {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY

                    handleMove(dx, dy)
                    handleHangUp(event.rawX, event.rawY)
                    lastX = event.rawX
                    lastY = event.rawY

                    middleGestureDetector.onTouchEvent(event)
                }
            }
            R.id.leftScale -> {
                if (touchId == R.id.leftScale && canScale) {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    handleScaleLeft(dx, dy)
                    lastX = event.rawX
                    lastY = event.rawY
                }
            }
            R.id.rightScale -> {
                if (touchId == R.id.rightScale && canScale) {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    handleScaleRight(dx, dy)
                    lastX = event.rawX
                    lastY = event.rawY
                }
            }
        }
    }

    private fun handleUpEvent(v: View, event: MotionEvent) {
        when (v.id) {
            R.id.textureView -> {
                if (touchId == R.id.textureView) handleTouch(event)
            }
            R.id.middleView -> {
                middleGestureDetector.onTouchEvent(event)
            }

            R.id.leftView -> {
                if (touchId == R.id.leftView) leftGestureDetector.onTouchEvent(event)
            }

            R.id.rightView -> {
                if (touchId == R.id.rightView) rightGestureDetector.onTouchEvent(event)
            }
            R.id.leftScale, R.id.rightScale -> {
                notifyWindowScale()
            }
        }
        touchId = -1
    }


    private var mScale = 1f
    private var beforeScaleHeight = freeformHeight

    /**
     */
    private fun handleScaleLeft(dx: Float, dy: Float) {

        if (dx > 0 && dy < 0) {
            val tempHeight = freeformHeight + dy
            val tempWidth = freeformWidth - dx

            if (tempHeight > MIN_HEIGHT && tempHeight <= maxFreeformScreenSize && tempWidth > MIN_WIDTH && tempWidth < realScreenWidth) {

                val maxMove = max(abs(dx), abs(dy)).roundToInt()
                freeformHeight -= maxMove
                freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

                if (freeformHeight > beforeScaleHeight) {
                    beforeScaleHeight = freeformHeight
                    notifyWindowScale()
                } else {
                    mScale = freeformHeight / beforeScaleHeight.toFloat()
                    binding.root.scaleX = mScale
                    binding.root.scaleY = mScale
                }
            }
        }

        else if (dx < 0 && dy > 0) {
            val tempHeight = freeformHeight + dy
            val tempWidth = freeformWidth - dx

            if (tempHeight > MIN_HEIGHT && tempHeight <= maxFreeformScreenSize && tempWidth > MIN_WIDTH && tempWidth < realScreenWidth) {
                val maxMove = max(abs(dx), abs(dy)).roundToInt()
                freeformHeight += maxMove
                freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

                if (freeformHeight > beforeScaleHeight) {
                    beforeScaleHeight = freeformHeight
                    notifyWindowScale()
                } else {
                    mScale = freeformHeight / beforeScaleHeight.toFloat()
                    binding.root.scaleX = mScale
                    binding.root.scaleY = mScale
                }
            }
        }
        callback.onScaleClick()
    }

    /**
     */
    private fun handleScaleRight(dx: Float, dy: Float) {

        if (dx < 0 && dy < 0) {
            val tempHeight = freeformHeight + dy
            val tempWidth = freeformWidth + dx

            if (tempHeight > MIN_HEIGHT && tempHeight <= maxFreeformScreenSize && tempWidth > MIN_WIDTH && tempWidth < realScreenWidth) {
                val maxMove = max(abs(dx), abs(dy)).roundToInt()
                freeformHeight -= maxMove
                freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

                if (freeformHeight > beforeScaleHeight) {
                    beforeScaleHeight = freeformHeight
                    notifyWindowScale()
                } else {
                    mScale = freeformHeight / beforeScaleHeight.toFloat()
                    binding.root.scaleX = mScale
                    binding.root.scaleY = mScale
                }
            }
        }

        else if (dx > 0 && dy > 0) {
            val tempHeight = freeformHeight + dy
            val tempWidth = freeformWidth + dx

            if (tempHeight > MIN_HEIGHT && tempHeight <= maxFreeformScreenSize && tempWidth > MIN_WIDTH && tempWidth < realScreenWidth) {
                val maxMove = max(abs(dx), abs(dy)).roundToInt()
                freeformHeight += maxMove
                freeformWidth = (freeformHeight * config.widthHeightRatio).roundToInt()

                if (freeformHeight > beforeScaleHeight) {
                    beforeScaleHeight = freeformHeight
                    notifyWindowScale()
                } else {
                    mScale = freeformHeight / beforeScaleHeight.toFloat()
                    binding.root.scaleX = mScale
                    binding.root.scaleY = mScale
                }
            }
        }
        callback.onScaleClick()
    }

    /**
     */
    private fun handleMove(dx: Float, dy: Float) {
        windowManager.updateViewLayout(binding.root, windowLayoutParams.apply {
            x = (x + dx).roundToInt()
            y = ((y + dy).roundToInt())
        })
    }

    private var setDisplayIdMethod: Method? = null
    /**
     */
    private fun handleTouch(event: MotionEvent) {
        if (inputManager != null) {
            val pointerCoords: Array<MotionEvent.PointerCoords?> = arrayOfNulls(event.pointerCount)
            val pointerProperties: Array<MotionEvent.PointerProperties?> = arrayOfNulls(event.pointerCount)
            for (i in 0 until event.pointerCount) {
                val oldCoords = MotionEvent.PointerCoords()
                val pointerProperty = MotionEvent.PointerProperties()
                event.getPointerCoords(i, oldCoords)
                event.getPointerProperties(i, pointerProperty)
                pointerCoords[i] = oldCoords
                pointerCoords[i]!!.apply {
                    x = oldCoords.x / scale
                    y = oldCoords.y / scale
                }
                pointerProperties[i] = pointerProperty
            }

            val newEvent = MotionEvent.obtain(
                event.downTime,
                event.eventTime,
                event.action,
                event.pointerCount,
                pointerProperties,
                pointerCoords,
                event.metaState,
                event.buttonState,
                event.xPrecision,
                event.yPrecision,
                event.deviceId,
                event.edgeFlags,
                event.source,
                event.flags
            )


            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setDisplayIdMethod?.invoke(newEvent, virtualDisplay.display.displayId)

                inputManager!!.injectInputEvent(newEvent, 0)
            } else {
                inputManager!!.injectInputEvent(newEvent, virtualDisplay.display.displayId)
            }
            newEvent.recycle()
        } else {
            val count = event.pointerCount
            val xArray = FloatArray(count)
            val yArray = FloatArray(count)

            for (i in 0 until count) {
                val coords = MotionEvent.PointerCoords()
                event.getPointerCoords(i, coords)
                xArray[i] = coords.x / scale
                yArray[i] = coords.y / scale
            }
            MiFreeform.me?.getControlService()?.touch(MotionEventBean(event.action, xArray, yArray, virtualDisplay.display.displayId))
        }
    }

    /**
     */
    private fun handleHangUp(rawX: Float, rawY: Float) {

        if (rawY >= realScreenHeight - hangUpTipSize) {

            if (rawX <= hangUpTipSize) {
                hangUpPosition[0] = true
                hangUpPosition[1] = false
                toHangUp()
            }

            else if (rawX >= realScreenWidth - hangUpTipSize) {
                hangUpPosition[0] = false
                hangUpPosition[1] = false
                toHangUp()
            }
        } else if (rawY <= hangUpTipSize) {

            if (rawX <= hangUpTipSize) {
                hangUpPosition[0] = true
                hangUpPosition[1] = true
                toHangUp()
            }

            else if (rawX >= realScreenWidth - hangUpTipSize) {
                hangUpPosition[0] = false
                hangUpPosition[1] = true
                toHangUp()
            }
        }
    }

    /**
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun toHangUp() {

        binding.bottomBar.root.visibility = View.GONE


        binding.leftScale.setOnTouchListener(null)
        binding.rightScale.setOnTouchListener(null)

        binding.textureView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                binding.bottomBar.root.visibility = View.VISIBLE

                binding.textureView.setOnTouchListener(this)
                binding.textureView.setOnTouchListener(this)
                binding.leftScale.setOnTouchListener(this)
                binding.rightScale.setOnTouchListener(this)

                if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
                    windowLayoutParams.apply {

                        width = freeformWidth + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                        height = freeformHeight + context.resources.getDimension(R.dimen.top_bar_height).toInt() + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
                        x = 0
                        y = 0
                    }

                    if (!FreeformHelper.screenIsPortrait(screenRotation)) {
                        windowLayoutParams.apply {
                            x = (width - realScreenWidth) / 2

                            y = 0
                        }
                    }

                } else {
                    windowLayoutParams.apply {
                        width = freeformHeight + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                        height = freeformWidth + context.resources.getDimension(R.dimen.bottom_bar_height).toInt() + context.resources.getDimension(R.dimen.freeform_shadow).toInt()
                        x = 0
                        y = 0
                    }

                    if (!FreeformHelper.screenIsPortrait(screenRotation)) {
                        windowLayoutParams.apply {
                            x = (width - realScreenWidth) / 2

                            y = 0
                        }
                    }
                }
                windowManager.updateViewLayout(binding.root, windowLayoutParams)
                isHangUp = false
                callback.onMoveClick()

                //iWindowManager?.thawDisplayRotation(virtualDisplay.display.displayId)

                setWindowNoUpdateAnimation()
            }
            true
        }

        setWindowEnableUpdateAnimation()
        if (virtualDisplayRotation == VIRTUAL_DISPLAY_ROTATION_PORTRAIT) {
            windowManager.updateViewLayout(binding.root, windowLayoutParams.apply {
                width = (HANGUP_HEIGHT * config.widthHeightRatio).roundToInt() + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                height = HANGUP_HEIGHT
                x = if (hangUpPosition[0]) ((realScreenWidth - HANGUP_HEIGHT * config.widthHeightRatio) / -2).roundToInt() else ((realScreenWidth - HANGUP_HEIGHT * config.widthHeightRatio) / 2).roundToInt()
                y = if (hangUpPosition[1]) (HANGUP_HEIGHT - realScreenHeight) / 2 else (realScreenHeight - HANGUP_HEIGHT) / 2
            })
        } else {
            windowManager.updateViewLayout(
                binding.root,
                windowLayoutParams.apply {
                    width = HANGUP_HEIGHT + 2 * context.resources.getDimension(R.dimen.scale_view_size).toInt()
                    height = (HANGUP_HEIGHT * config.widthHeightRatio).roundToInt()

                    x = if (hangUpPosition[0]) (realScreenWidth - HANGUP_HEIGHT) / -2 else (realScreenWidth - HANGUP_HEIGHT) / 2
                    y = if (hangUpPosition[1]) ((HANGUP_HEIGHT * config.widthHeightRatio - realScreenHeight) / 2).roundToInt() else ((realScreenHeight - HANGUP_HEIGHT * config.widthHeightRatio) / 2).roundToInt()
                }
            )
        }


        //iWindowManager?.freezeDisplayRotation(virtualDisplay.display.displayId, -1)
        isHangUp = true
    }

    fun destroy() {
        isDestroy = true
        try {
            windowManager.removeViewImmediate(binding.root)
        }catch (e: Exception) { }

        try {
            virtualDisplay.surface.release()
            virtualDisplay.release()
        } catch (e: Exception) {}

        try {

            displayManager.unregisterDisplayListener(displayListener)
        } catch (e: Exception) {}


        try {
            screenListener.unregisterListener()
        } catch (e: Exception) {}


        FreeformHelper.removeFreeformFromSet(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activityTaskManager?.unregisterTaskStackListener(taskStackListener)
        }
    }

    init {
        if (MiFreeform.me?.getControlService()?.asBinder()?.pingBinder() == true) {

            if (FreeformHelper.isAppInFreeform(config.packageName, config.userId)) {
                FreeformHelper.getFreeformStackSet().getByPackageName(config.packageName, config.userId)?.moveToFirst()
            } else if (FreeformHelper.isAppInMiniFreeform(config.packageName, config.userId)) {
                FreeformHelper.getMiniFreeformStackSet().getByPackageName(config.packageName, config.userId)?.fromBackstage()
            } else {
                initSystemService()
                initConfig()


                if (config.packageName == YOUTUBE) {
                    config.activityName = YOUTUBE_ACTIVITY
                }
                if (config.packageName == QQ) {
                    config.freeformDpi = FreeformHelper.getScreenDpi(context)
                }
                initView()
            }
        }
        else {
            MiFreeform.me?.initShizuku()
            Toast.makeText(context, context.getString(R.string.service_not_running), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val TAG = "FreeformView"

        private const val MIN_WIDTH = 400
        private const val MIN_HEIGHT = 600

        private const val HANGUP_HEIGHT = 500

        private const val QQ = "com.tencent.mobileqq"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val YOUTUBE_ACTIVITY = "com.google.android.youtube.HomeActivity"

        const val REMEMBER_X = "freeform_remember_x"
        const val REMEMBER_Y = "freeform_remember_y"
        const val REMEMBER_LAND_X = "freeform_remember_land_x"
        const val REMEMBER_LAND_Y = "freeform_remember_land_y"
        const val REMEMBER_HEIGHT = "freeform_remember_height"
        const val REMEMBER_LAND_HEIGHT = "freeform_remember_land_height"

        private const val VIRTUAL_DISPLAY_ROTATION_PORTRAIT = 1
        private const val VIRTUAL_DISPLAY_ROTATION_LANDSCAPE = 0
    }

    /**
     */
    interface Callback {
        fun onMoveClick()
        fun onCloseClick()
        fun onBackClick()
        fun onToBackStageClick()
        fun onToFullClick()
        fun onScaleClick()
        fun onSuccess()
    }
}