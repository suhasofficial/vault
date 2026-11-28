package com.suhasofficially.vault.data

import android.content.Context
import android.content.SharedPreferences

class ProManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("vault_pro_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_PRO_USER = "is_pro_user"
        private const val KEY_PDF_EXPORT_COUNT = "pdf_export_count"
        private const val MAX_FREE_PDF_EXPORTS = 3

        // Free tier limits
        const val FREE_PDF_EXPORTS = 3
        const val FREE_RECEIPT_ATTACHMENTS = 3
        
        // SharedPreferences keys
        const val KEY_PDF_COUNT = "pdf_export_count"
        const val KEY_RECEIPT_COUNT = 
            "receipt_attachment_count"
        const val KEY_IS_PRO = "is_pro_user"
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

    // PDF Export
    fun incrementPdfCount() {
        prefs.edit()
            .putInt(KEY_PDF_COUNT, 
                getPdfExportCount() + 1)
            .apply()
    }

    fun getRemainingPdfExports(): Int {
        return if (isProUser()) -1
        else maxOf(0, 
            FREE_PDF_EXPORTS - getPdfExportCount())
    }

    // Receipt Attachment
    fun getReceiptCount(): Int {
        return prefs.getInt(KEY_RECEIPT_COUNT, 0)
    }

    fun incrementReceiptCount() {
        prefs.edit()
            .putInt(KEY_RECEIPT_COUNT,
                getReceiptCount() + 1)
            .apply()
    }

    fun canAttachReceipt(): Boolean {
        return isProUser() || 
            getReceiptCount() < FREE_RECEIPT_ATTACHMENTS
    }

    fun getRemainingReceiptAttachments(): Int {
        return if (isProUser()) -1
        else maxOf(0,
            FREE_RECEIPT_ATTACHMENTS - getReceiptCount())
    }

    // Widget
    fun canUseWidget(): Boolean {
        return isProUser()
    }

    // Scheduled Backup
    fun canUseScheduledBackup(): Boolean {
        return isProUser()
    }

    // Google Drive
    fun canUseGoogleDrive(): Boolean {
        return isProUser()
    }

    // CSV
    fun canUseCsv(): Boolean {
        return isProUser()
    }
}
