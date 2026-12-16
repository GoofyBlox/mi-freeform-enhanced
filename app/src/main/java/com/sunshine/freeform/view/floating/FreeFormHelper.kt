package com.sunshine.freeform.view.floating

import com.sunshine.freeform.utils.StackSet
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlin.collections.HashSet

/**
 * @author sunshine
 * @date 2022/1/6
 */
@DelicateCoroutinesApi
object FreeFormHelper {
    private const val TAG = "FreeFormHelper"


    var displayIdStackSet = StackSet<Int>()


    var freeFormViewSet = HashSet<FreeFormView>()

    /**
     */
    fun hasFreeFormWindow(command: String): Boolean {
        freeFormViewSet.forEach {
            if (command == it.command) return true
        }
        return false
    }

    fun onOrientationChanged(){
        freeFormViewSet.forEach {
            it.onOrientationChanged()
        }
    }
}