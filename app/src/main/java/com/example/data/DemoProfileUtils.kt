package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal object DemoProfileUtils {
    fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun generateMonthsRange(startMonth: String, endMonth: String): List<String> {
        val result = mutableListOf<String>()
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(startMonth) ?: Date()
        val endTime = sdf.parse(endMonth)?.time ?: Date().time

        while (cal.timeInMillis <= endTime) {
            result.add(sdf.format(cal.time))
            cal.add(Calendar.MONTH, 1)
        }
        return result
    }
}
