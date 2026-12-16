package com.sunshine.freeform.utils

/**
 * @author sunshine
 * @date 2021/3/18
 */
class StackSet<T> {

    private val elementData = ArrayList<T>()

    /**
     */
    fun push(element: T) {
        elementData.remove(element)
        elementData.add(element)
    }

    fun pop(): T {
        return elementData.removeAt(elementData.size - 1)
    }

    fun peek(): T {
        return elementData[elementData.size - 1]
    }
}