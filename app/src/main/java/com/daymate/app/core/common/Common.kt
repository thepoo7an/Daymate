package com.daymate.app.core.common

import android.util.Log
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object UuidGen {
    fun newId(): String = UUID.randomUUID().toString()
}

object PersianDigits {
    private val map = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersian(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(map[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toPersian(value: Int): String = toPersian(value.toString())

    fun toPersianTwoDigits(value: Int): String = toPersian(value.toString().padStart(2, '0'))

    fun toLatin(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}

/**
 * Structured logger that avoids emitting personal reminder or appointment content.
 */
object DayMateLogger {
    private const val TAG = "DayMate"

    fun info(component: String, event: String, detail: String = "") {
        val suffix = if (detail.isBlank()) "" else " | $detail"
        Log.i("$TAG/$component", "$event$suffix")
    }

    fun warn(component: String, event: String, detail: String = "", throwable: Throwable? = null) {
        val suffix = if (detail.isBlank()) "" else " | $detail"
        if (throwable != null) {
            Log.w("$TAG/$component", "$event$suffix", throwable)
        } else {
            Log.w("$TAG/$component", "$event$suffix")
        }
    }

    fun error(component: String, event: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e("$TAG/$component", event, throwable)
        } else {
            Log.e("$TAG/$component", event)
        }
    }
}
