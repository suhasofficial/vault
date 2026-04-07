package com.suhasofficially.vault.ui

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.*

object VaultDateUtils {
    private val standardFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val dbDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun formatDate(dateString: String?): String {
        if (dateString.isNullOrEmpty()) return ""
        
        // Try parsing as millis first
        val millis = dateString.toLongOrNull()
        if (millis != null) {
            return standardFormat.format(Date(millis))
        }
        
        // Try parsing as yyyy-MM-dd
        return try {
            val date = dbDateFormat.parse(dateString)
            if (date != null) standardFormat.format(date) else dateString
        } catch (e: Exception) {
            dateString
        }
    }

    fun formatDate(millis: Long): String {
        return standardFormat.format(Date(millis))
    }

    fun formatDateHeader(dateString: String?): String {
        if (dateString.isNullOrEmpty()) return ""
        
        val millis = dateString.toLongOrNull() ?: try {
            dbDateFormat.parse(dateString)?.time
        } catch (e: Exception) {
            null
        } ?: return dateString
        
        return when {
            DateUtils.isToday(millis) -> "TODAY"
            DateUtils.isToday(millis + DateUtils.DAY_IN_MILLIS) -> "YESTERDAY"
            else -> standardFormat.format(Date(millis))
        }
    }

    fun getDaySuffix(day: Int): String {
        if (day in 11..13) return "th"
        return when (day % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
}
