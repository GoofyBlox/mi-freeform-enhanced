package com.goofyz.freeform.app

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.lifecycle.*
import com.google.android.material.color.DynamicColors
import com.goofyz.freeform.BuildConfig
import com.goofyz.freeform.IControlService
import com.goofyz.freeform.service.ControlService
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.sui.Sui
import java.lang.StringBuilder

/**
 * @author sunshine
 * @date 2021/3/17
 */
class MiFreeform : Application() {
    val isRunning = MutableLiveData(false)
    private var controlService: IControlService? = null

    private val onRequestPermissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SUI_CODE && grantResult == PackageManager.PERMISSION_GRANTED) {
                initShizuku()
            }
        }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(SUI_CODE)
        } else {
            initShizuku()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        isRunning.postValue(false)
    }

    private val userServiceArgs =
        Shizuku.UserServiceArgs(
            ComponentName(
                BuildConfig.APPLICATION_ID,
                ControlService::class.java.name
            )
        ).processNameSuffix("service")

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceDisconnected(name: ComponentName?) {
            isRunning.value = false
            controlService = null
        }

        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            controlService = IControlService.Stub.asInterface(service)
            if (controlService!!.init()) isRunning.value = true
        }
    }

    companion object {
        fun applyTheme(mode: String?) {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(when (mode) {
                "light" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                "dark" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            })
        }

        var me: MiFreeform? = null
        private const val TAG = "MiFreeForm"
        const val PACKAGE_NAME = "com.goofyz.freeform"

        const val VERSION = 1

        const val VERSION_PRIVACY = 1
        const val APP_SETTINGS_NAME = "app_settings"
        private const val SUI_CODE = 0

        private val log = StringBuilder()

        fun addLog(tag: String, functionName: String,  e: Exception) {
            log.append("$tag,$functionName:${e.message}")
        }

        init {
            Sui.init(BuildConfig.APPLICATION_ID)
        }
    }

    override fun onCreate() {
        super.onCreate()
        me = this

        val settings = getSharedPreferences(APP_SETTINGS_NAME, Context.MODE_PRIVATE)
        applyTheme(settings.getString("appearance", "system"))
        DynamicColors.applyToActivitiesIfAvailable(this)

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addRequestPermissionResultListener(onRequestPermissionResultListener)
        Shizuku.addBinderDeadListener(binderDeadListener)

    }

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("")
        }
    }

    private fun bindShizukuService() {
        try {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        } catch (e: Exception) {
            addLog(TAG, "bindShizukuService", e)
        }
    }

    fun initShizuku() {
        if (controlService?.asBinder()?.pingBinder() == true) return
        bindShizukuService()
    }

    fun initShizuku(callback: ShizukuBindCallback) {
        initShizuku()
    }

    fun getControlService() = controlService

    interface ShizukuBindCallback {
        fun onBind()
    }
}