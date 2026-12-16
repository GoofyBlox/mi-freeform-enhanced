package com.sunshine.freeform.ui.freeform

/**
 * @author sunshine
 * @date 2021/3/18
 */
class StackSet {

    private val elementData = ArrayList<FreeformViewAbs>()

    /**
     */
    fun push(element: FreeformViewAbs) {
        elementData.remove(element)
        elementData.add(element)
    }

    fun pop(): FreeformViewAbs {
        return elementData.removeAt(elementData.size - 1)
    }

    fun peek(): FreeformViewAbs {
        return elementData[elementData.size - 1]
    }

    fun remove(element: FreeformViewAbs) {
        elementData.remove(element)
    }

    fun containsFreeform(packageName: String, userId: Int): Boolean {
        elementData.forEach {
            if (it.config.packageName == packageName && it.config.userId == userId) {
                return true
            }
        }
        return false
    }

    fun size(): Int {
        return elementData.size
    }

    fun get(index: Int): FreeformViewAbs {
        return elementData[index]
    }

    fun getByPackageName(packageName: String, userId: Int): FreeformViewAbs? {
        elementData.forEach {
            if (it.config.packageName == packageName && it.config.userId == userId) {
                return it
            }
        }
        return null
    }
}