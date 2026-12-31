package com.example.diyprogresslog

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

private val followUpDatePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

internal fun isValidFollowUpDate(value: String): Boolean {
    if (value.isEmpty()) return true
    if (!followUpDatePattern.matches(value)) return false

    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
    }
    return format.parse(value, ParsePosition(0)) != null
}