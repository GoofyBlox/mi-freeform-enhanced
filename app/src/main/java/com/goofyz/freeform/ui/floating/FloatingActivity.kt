package com.goofyz.freeform.ui.floating

import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast
import com.goofyz.freeform.R
import com.goofyz.freeform.app.MiFreeform
import com.goofyz.freeform.service.ForegroundService
import com.goofyz.freeform.service.KeepAliveService
import com.goofyz.freeform.utils.PermissionUtils
import com.goofyz.freeform.utils.ServiceUtils

/**
 */
class FloatingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_floating)

        val sp = getSharedPreferences(MiFreeform.APP_SETTINGS_NAME, Context.MODE_PRIVATE)
        when (sp.getInt("service_type", KeepAliveService.SERVICE_TYPE)) {
            KeepAliveService.SERVICE_TYPE -> {
                if (PermissionUtils.isAccessibilitySettingsOn(this)) {
                    sp.edit().putBoolean("to_show_floating", !sp.getBoolean("to_show_floating", false)).apply()
                } else {
                    Toast.makeText(this, getString(R.string.require_accessibility), Toast.LENGTH_SHORT).show()
                }
            }
            ForegroundService.SERVICE_TYPE -> {
                if (ServiceUtils.isServiceWork(this, "com.goofyz.freeform.service.ForegroundService")) {
                    sp.edit().putBoolean("to_show_floating", !sp.getBoolean("to_show_floating", false)).apply()
                } else {
                    startForegroundService(Intent(this, ForegroundService::class.java))
                    if (ServiceUtils.isServiceWork(this, "com.goofyz.freeform.service.ForegroundService")) {
                        sp.edit().putBoolean("to_show_floating", !sp.getBoolean("to_show_floating", false)).apply()
                    } else {
                        Toast.makeText(this, getString(R.string.require_foreground), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        finish()
    }
}