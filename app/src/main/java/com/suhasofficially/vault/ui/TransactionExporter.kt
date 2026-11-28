package com.suhasofficially.vault.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.suhasofficially.vault.data.model.VaultTransaction
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object TransactionExporter {

    fun exportCsv(
        context: Context,
        transactions: List<VaultTransaction>,
        currencySymbol: String
    ): File? {
        return try {
            val file = File(context.cacheDir, "vault_transactions_${System.currentTimeMillis()}.csv")
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            file.printWriter().use { out ->
                out.println("Date,Title,Category,Type,Amount ($currencySymbol),Notes")
                transactions.sortedByDescending { it.date.toLongOrNull() ?: 0L }.forEach { tx ->
                    val dateStr = tx.date.toLongOrNull()?.let { sdf.format(Date(it)) } ?: tx.date
                    val cleanTitle = tx.name.replace("\"", "\"\"")
                    val cleanCat = tx.category.replace("\"", "\"\"")
                    val cleanDesc = tx.description.replace("\"", "\"\"")
                    out.println("\"$dateStr\",\"$cleanTitle\",\"$cleanCat\",\"${tx.type}\",\"${tx.amount}\",\"$cleanDesc\"")
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun exportExcel(
        context: Context,
        transactions: List<VaultTransaction>,
        currencySymbol: String
    ): File? {
        return try {
            // Generates an Excel-compatible tab-delimited spreadsheet (.xls)
            val file = File(context.cacheDir, "vault_transactions_${System.currentTimeMillis()}.xls")
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            file.printWriter().use { out ->
                out.println("Date\tTitle\tCategory\tType\tAmount ($currencySymbol)\tNotes")
                transactions.sortedByDescending { it.date.toLongOrNull() ?: 0L }.forEach { tx ->
                    val dateStr = tx.date.toLongOrNull()?.let { sdf.format(Date(it)) } ?: tx.date
                    val cleanTitle = tx.name.replace("\t", " ")
                    val cleanCat = tx.category.replace("\t", " ")
                    val cleanDesc = tx.description.replace("\t", " ")
                    out.println("$dateStr\t$cleanTitle\t$cleanCat\t${tx.type}\t${tx.amount}\t$cleanDesc")
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String = "Export Transactions") {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error sharing file: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
