package com.example.smartfinance.utils

import com.example.smartfinance.dao.TransactionHistoryItem

/**
 * Tiện ích định dạng nội dung sao kê CSV an toàn khi dữ liệu chứa dấu phẩy hoặc ngoặc kép.
 */
object CsvExportHelper {

    fun escapeCell(value: String): String {
        val normalized = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return "\"${normalized.replace("\"", "\"\"")}\""
    }

    fun buildTransactionsCsv(transactions: List<TransactionHistoryItem>): String {
        val sb = StringBuilder()
        sb.append("Mã GD,Ngày,Giờ,Loại,Danh mục,Ví,Số tiền,Ghi chú\n")
        transactions.forEach { t ->
            val typeStr = if (t.type == "EXPENSE") "Chi tiêu" else "Thu tiền"
            sb.append(t.transactionId)
                .append(',')
                .append(t.transactionDate)
                .append(',')
                .append(t.transactionTime)
                .append(',')
                .append(typeStr)
                .append(',')
                .append(escapeCell(t.categoryName))
                .append(',')
                .append(escapeCell(t.walletName))
                .append(',')
                .append(t.amount)
                .append(',')
                .append(escapeCell(t.note))
                .append('\n')
        }
        return sb.toString()
    }
}
