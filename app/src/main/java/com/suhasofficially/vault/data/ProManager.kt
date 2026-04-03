package com.suhasofficially.vault.data

import android.content.Context
import android.content.SharedPreferences

class ProManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("vault_pro_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_PRO_USER = "is_pro_user"
        private const val KEY_PDF_EXPORT_COUNT = "pdf_export_count"
        private const val MAX_FREE_PDF_EXPORTS = 3
    }

    fun isProUser(): Boolean {
        // Defaulting to true for testing as requested
        return prefs.getBoolean(KEY_IS_PRO_USER, true)
    }

    fun setProUser(isPro: Boolean) {
        prefs.edit().putBoolean(KEY_IS_PRO_USER, isPro).apply()
    }

    fun getPdfExportCount(): Int {
        return prefs.getInt(KEY_PDF_EXPORT_COUNT, 0)
    }

    fun incrementPdfExportCount() {
        val current = getPdfExportCount()
        prefs.edit().putInt(KEY_PDF_EXPORT_COUNT, current + 1).apply()
    }

    fun canExportPdf(): Boolean {
        return isProUser() || getPdfExportCount() < MAX_FREE_PDF_EXPORTS
    }

    fun getRemainingFreeExports(): Int {
        val remaining = MAX_FREE_PDF_EXPORTS - getPdfExportCount()
        return if (remaining > 0) remaining else 0
    }
}
