package com.sunshine.freeform.ui.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import android.widget.LinearLayout
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import com.github.promeg.pinyinhelper.Pinyin
import com.sunshine.freeform.R
import com.sunshine.freeform.room.FreeFormAppsEntity
import com.sunshine.freeform.ui.view.WaveSideBarView
import com.sunshine.freeform.utils.PackageUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.*
import kotlin.collections.ArrayList
import kotlin.collections.HashMap
import kotlin.math.max
import kotlin.math.min

/**
 * @date 2022/8/23
 * @author sunshine0523
 */
class ChooseAppFloatingView(
    private val context: Context,
    var showPositionX: Int,
    private val removeCallback: OnWindowRemoveCallback
){

    private val windowManager: WindowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val displayManager: DisplayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val defaultDisplay: Display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)

    //scope
    private val scope = MainScope()


    private val launcherApps: LauncherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager: UserManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val userHandleMap = HashMap<Int, UserHandle>()

    private val chooseAppFloatingViewModel = ChooseAppFloatingViewModel(context)
    private var allFreeFormApps: ArrayList<FreeFormAppsEntity>? = null

    private var floatingView: View? = null
    private var floatingViewLayoutParams = WindowManager.LayoutParams()
    private var allAppsView: View? = null


    private var screenRotation = context.resources.configuration.orientation


    private var allAppsList = ArrayList<LauncherActivityInfo>()

    private var appsPinyinMap = HashMap<String, String>()

    companion object {
        private const val TAG = "ChooseAppFloatingView"
    }

    init {
        userManager.userProfiles.forEach {
            userHandleMap[com.sunshine.freeform.systemapi.UserHandle.getUserId(it)] = it
        }
    }

    fun showFloatingView() {
        scope.launch(Dispatchers.IO) {
            allFreeFormApps = chooseAppFloatingViewModel.getAllFreeFormApps().first() as ArrayList<FreeFormAppsEntity>?
            withContext(Dispatchers.Main) {
                floatingView = LayoutInflater.from(context).inflate(R.layout.view_choose_app_floating, null, false)
                floatingViewLayoutParams.apply {
                    width = WindowManager.LayoutParams.MATCH_PARENT
                    height = WindowManager.LayoutParams.MATCH_PARENT

                    type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    format = PixelFormat.RGBA_8888
                    gravity = Gravity.CENTER_VERTICAL

                    val width = if (defaultDisplay.rotation == Surface.ROTATION_0 || defaultDisplay.rotation == Surface.ROTATION_180) {
                        min(context.resources.displayMetrics.heightPixels, context.resources.displayMetrics.widthPixels)
                    } else {
                        max(context.resources.displayMetrics.heightPixels, context.resources.displayMetrics.widthPixels)
                    }
                    x = width / 2
                    windowAnimations = android.R.style.Animation_Dialog
                }

                setFloatingViewContent(floatingView)

                //click out to remove
                floatingView?.setOnClickListener {
                    removeWindow()
                }

                try {
                    windowManager.addView(floatingView, floatingViewLayoutParams)
                } catch (e: Exception) {
                    windowManager.removeViewImmediate(floatingView)
                    if (Settings.canDrawOverlays(context)) {
                        windowManager.addView(floatingView, floatingViewLayoutParams.apply {
                            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        })
                    } else {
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
    }

    /**
     */
    fun onScreenRotationChanged(newRotation: Int) {
        screenRotation = newRotation
        try {
            windowManager.removeViewImmediate(floatingView)
        }catch (e: Exception){ }
        try {
            windowManager.removeViewImmediate(allAppsView)
        }catch (e: Exception) { }
        removeCallback.onChooseAppWindowRemove()
    }

    /**
     */
    private fun setFloatingViewContent(floatingView: View?) {

        val recyclerAppsLayout = LayoutInflater.from(context).inflate(R.layout.view_choose_app_floting_view_recycler_app, null, false)
        val recyclerView: RecyclerView = recyclerAppsLayout.findViewById(R.id.recycler_view)


        if (showPositionX == -1)
            floatingView?.findViewById<LinearLayout>(R.id.recycler_view_contain_left)?.addView(recyclerAppsLayout)
        else floatingView?.findViewById<LinearLayout>(R.id.recycler_view_contain_right)?.addView(recyclerAppsLayout)


        val noInstallAppsList = ArrayList<FreeFormAppsEntity>()
        allFreeFormApps?.forEach {
            if (it.userId == 0) {
                if (!PackageUtils.hasInstallThisPackage(it.packageName, context.packageManager)) {
                    noInstallAppsList.add(it)
                }
            } else {
                val userHandle = if (userHandleMap.containsKey(it.userId)) userHandleMap[it.userId]!! else userHandleMap[0]!!
                if (!PackageUtils.hasInstallThisPackageWithUserId(it.packageName, launcherApps, userHandle)) {
                    noInstallAppsList.add(it)
                }
            }
        }
        noInstallAppsList.forEach {
            allFreeFormApps?.remove(it)
        }

        Collections.sort(allFreeFormApps, AppsComparable())

        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = ChooseAppFloatingAdapter(
            context,
            allFreeFormApps,
            object: ClickListener() {
                override fun onClick() {
                    removeWindow()
                }
            },
            object: ClickListener() {
                override fun onClick() {
                    try {
                        windowManager.removeViewImmediate(floatingView)
                    } catch (e: Exception) {}
                    showAllAppsView()
                }
            }
        )

        if (noInstallAppsList.isNotEmpty()) {
            //Delete NOT install apps from db
            scope.launch(Dispatchers.IO) {
                chooseAppFloatingViewModel.deleteNotInstall(noInstallAppsList)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showAllAppsView() {
        if (Settings.canDrawOverlays(context)) {
            val point = Point()
            val dm = DisplayMetrics()
            windowManager.defaultDisplay.getSize(point)
            windowManager.defaultDisplay.getMetrics(dm)

            var realWidth = 0
            var realHeight = 0
            var overlayWidth = 0
            var overlayHeight = 0

            if (defaultDisplay.rotation == Surface.ROTATION_90 || defaultDisplay.rotation == Surface.ROTATION_270) {
                realWidth = max(point.x, point.y)
                realHeight = min(point.x, point.y)
                overlayWidth = realWidth / 2
                overlayHeight = realHeight
            } else {
                realWidth = min(point.x, point.y)
                realHeight = max(point.x, point.y)
                overlayWidth = realWidth / 4 * 3
                overlayHeight = realHeight / 3 * 2
            }

            allAppsView = LayoutInflater.from(context).inflate(R.layout.view_all_apps, null, false)
            val layoutParams = WindowManager.LayoutParams().apply {
                width = overlayWidth
                height = overlayHeight
                type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                format = PixelFormat.RGBA_8888
                gravity = Gravity.CENTER_VERTICAL
            }
            val recyclerView = allAppsView!!.findViewById<RecyclerView>(R.id.recyclerView)
            val lottieAnimationView = allAppsView!!.findViewById<LottieAnimationView>(R.id.lottieView)

            scope.launch(Dispatchers.IO) {
                allAppsList.clear()
                userManager.userProfiles.forEach {
                    allAppsList.addAll(launcherApps.getActivityList(null, it))
                }

                allAppsList.forEach {
                    appsPinyinMap[it.label.toString()] = Pinyin.toPinyin(it.label[0])
                }
                Collections.sort(allAppsList, PinyinComparable())

                withContext(Dispatchers.Main) {
                    lottieAnimationView.cancelAnimation()
                    lottieAnimationView.animate().alpha(0f).setDuration(300).start()

                    val adapter = AllAppsAdapter(
                        context,
                        allAppsList,
                        object : ClickListener() {
                            override fun onClick() {
                                try {
                                    windowManager.removeViewImmediate(allAppsView)
                                }catch (e: Exception) {}

                                removeCallback.onChooseAppWindowRemove()
                            }
                        }
                    )
                    recyclerView.layoutManager = GridLayoutManager(context, 3)
                    recyclerView.adapter = adapter

                    allAppsView!!.findViewById<WaveSideBarView>(R.id.waveSideBarView).setOnTouchLetterChangeListener {
                        val pos = adapter.getIndex(it)
                        if(pos != -1){
                            recyclerView.scrollToPosition(pos)
                            val layoutManager = recyclerView.layoutManager as GridLayoutManager
                            layoutManager.scrollToPositionWithOffset(pos, 0)
                        }
                    }


                    allAppsView!!.setOnTouchListener { _, _ ->
                        try {
                            windowManager.removeViewImmediate(allAppsView)
                        } catch (e: Exception) {

                        }
                        removeCallback.onChooseAppWindowRemove()
                        true
                    }
                }
            }

            windowManager.addView(allAppsView, layoutParams)
        } else {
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

    private fun removeWindow() {
        try {
            windowManager.removeViewImmediate(floatingView)
        } catch (e: Exception) {}

        removeCallback.onChooseAppWindowRemove()
    }

    /**
     */
    inner class AppsComparable: Comparator<FreeFormAppsEntity> {
        override fun compare(o1: FreeFormAppsEntity?, o2: FreeFormAppsEntity?): Int {
            return o1!!.sortNum.compareTo(o2!!.sortNum)
        }
    }

    /**
     */
    inner class PinyinComparable : Comparator<LauncherActivityInfo>{
        override fun compare(o1: LauncherActivityInfo?, o2: LauncherActivityInfo?): Int {
            return appsPinyinMap[o1!!.label]!!.compareTo(appsPinyinMap[o2!!.label]!!)
        }
    }

    /**
     */
    interface OnWindowRemoveCallback {
        fun onChooseAppWindowRemove()
    }

    /**
     */
    abstract class ClickListener {
        open fun onClick() {}
    }
}