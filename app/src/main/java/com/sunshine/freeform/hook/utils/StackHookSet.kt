package com.sunshine.freeform.hook.utils

/**
 * @author sunshine
 * @date 2021/3/18
 */
class StackHookSet<T> {

    private val elementData = ArrayList<T>()

    /**
     */
    fun push(element: T) {
        elementData.remove(element)
        elementData.add(element)
    }

    fun pop(): T? {
        if (elementData.size <= 0) return null
        return elementData.removeAt(elementData.size - 1)
    }

    fun peek(): T {
        return elementData[elementData.size - 1]
    }

    fun size(): Int {
        return elementData.size
    }
}