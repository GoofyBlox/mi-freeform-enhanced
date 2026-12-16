package com.goofyz.freeform

import com.goofyz.freeform.ui.freeform.WindowSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ResizeTest {
    private fun drag(x: Float, y: Float, free: Boolean = false) =
        WindowSize.resize(500, 800, 750, 1500, x, y, free)

    @Test fun singleAxisDragsKeepRatio() {
        assertEquals(WindowSize(600, 960), drag(100f, 0f))
        assertEquals(WindowSize(400, 640), drag(0f, -160f))
    }

    @Test fun boundsClampInsteadOfRejecting() {
        assertEquals(WindowSize(750, 1200), drag(4000f, 0f))
        assertEquals(WindowSize(300, 480), drag(0f, -4000f))
    }

    @Test fun independentAxes() {
        assertEquals(WindowSize(600, 700), drag(100f, -100f, true))
    }
}
