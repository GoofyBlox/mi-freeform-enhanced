package com.sunshine.freeform.utils

import android.content.pm.PackageManager

/**
 * @author sunshine
 * @date 2021/3/22
 */
object PackageUtils {
    

    fun hasInstallThisPackage(packageName: String, packageManager: PackageManager): Boolean {
        return try {
            packageManager.getApplicationInfo(packageName, 0)
            true
        } catch (e: Exception) {
            false
        }
    }
}