package com.sunshine.freeform.hook.utils

import android.content.res.Configuration
import com.sunshine.freeform.hook.view.FreeFormHookWindowAbs


/**
 * @author sunshine
 * @date 2021/8/1
 */
object FreeFormHookUtils {


    var displayIdStackSet = StackHookSet<Int>()

    var dpi = 300


    var orientation = Configuration.ORIENTATION_PORTRAIT


    var freeFormViewSet = HashSet<FreeFormHookWindowAbs>()
}