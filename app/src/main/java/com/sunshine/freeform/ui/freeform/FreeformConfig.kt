package com.sunshine.freeform.ui.freeform

data class FreeformConfig(

    var useCustomConfig: Boolean = false,

    var packageName: String,

    var activityName: String,

    var userId: Int,

    var maxHeight: Int = 1,

    var freeformDpi: Int = 1,

    var widthHeightRatio: Float = 10f / 16f,

    var useSuiRefuseToFullScreen: Boolean = false,

    var changeDpi: Boolean = false,

    @Deprecated("", ReplaceWith(""))
    var compatibleMode: Boolean = false,
    var rememberPosition: Boolean = false,

    var rememberX: Int = 0,
    var rememberY: Int = 0,

    var manualAdjustFreeformRotation: Boolean = false,

    var autoScale: Boolean = false
) {

}