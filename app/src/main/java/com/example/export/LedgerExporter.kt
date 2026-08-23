package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.CustomerWithBalance
import com.example.data.model.LedgerHistoryEntry
import com.example.data.model.LedgerEntryType
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LedgerExporter {

    fun exportAndShareLedger(
        context: Context,
        shopName: String,
        customers: List<CustomerWithBalance>,
        activityEntries: List<LedgerHistoryEntry>
    ): Boolean {
        try {
            val dateFormat = SimpleDateFormat("dd-MMM-yyyy HH:mm", Locale.getDefault())
            val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val timestamp = fileDateFormat.format(Date())

            val fileName = "Lendy_Ledger_${shopName.replace(" ", "_")}_$timestamp.csv"
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, fileName)

            FileWriter(file).use { writer ->
                // Header
                writer.append("LENDY - VOICE CREDIT LEDGER REPORT\n")
                writer.append("Shop Name,\"${escapeCsv(shopName)}\"\n")
                writer.append("Export Date,\"${dateFormat.format(Date())}\"\n")
                writer.append("\n")

                // Section 1: Customer Dues Summary
                writer.append("--- CUSTOMER BALANCES SUMMARY ---\n")
                writer.append("Customer Name,Phone,Total Purchases (INR),Total Paid (INR),Current Outstanding Due (INR),Status\n")
                for (c in customers) {
                    val status = if (c.totalDue > 0) "DUE PENDING" else "SETTLED"
                    writer.append("\"${escapeCsv(c.customer.name)}\",")
                    writer.append("\"${escapeCsv(c.customer.phone ?: "-")}\",")
                    writer.append("${String.format(Locale.ROOT, "%.2f", c.totalPurchases)},")
                    writer.append("${String.format(Locale.ROOT, "%.2f", c.totalPaid)},")
                    writer.append("${String.format(Locale.ROOT, "%.2f", c.totalDue)},")
                    writer.append("\"$status\"\n")
                }

                writer.append("\n")

                // Section 2: Complete Transaction & Payment Activity Log
                writer.append("--- COMPLETE TRANSACTION & PAYMENT HISTORY ---\n")
                writer.append("Date & Time,Type,Customer Name,Total Amount (INR),Paid at Entry (INR),Due Generated (INR),Details / Notes,Edited\n")
                for (entry in activityEntries) {
                    val typeStr = if (entry.type == LedgerEntryType.SALE) "SALE" else "PAYMENT RECEIVED"
                    val dateStr = dateFormat.format(Date(entry.timestamp))
                    val isEditedStr = if (entry.isEdited) "YES" else "NO"

                    writer.append("\"$dateStr\",")
                    writer.append("\"$typeStr\",")
                    writer.append("\"${escapeCsv(entry.customerName)}\",")
                    writer.append("${String.format(Locale.ROOT, "%.2f", entry.totalAmount)},")
                    writer.append("${String.format(Locale.ROOT, "%.2f", entry.paidAmount)},")
                    writer.append("${String.format(Locale.ROOT, "%.2f", entry.dueAmount)},")
                    writer.append("\"${escapeCsv(entry.itemsSummary)}\",")
                    writer.append("\"$isEditedStr\"\n")
                }
            }

            // Share File via FileProvider
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Lendy Ledger Export - $shopName")
                putExtra(Intent.EXTRA_TEXT, "Here is the exported credit ledger report from Lendy for $shopName.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Export Ledger Spreadsheet")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    private fun escapeCsv(value: String): String {
        return value.replace("\"", "\"\"")
    }
}
