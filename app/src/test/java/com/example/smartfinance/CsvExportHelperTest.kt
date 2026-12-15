package com.example.smartfinance

import com.example.smartfinance.dao.TransactionHistoryItem
import com.example.smartfinance.utils.CsvExportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExportHelperTest {

    @Test
    fun escapeCell_escapesQuotesAndNewlines() {
        val escaped = CsvExportHelper.escapeCell("Ăn \"phở\", trà đá\nGhi chú")
        assertEquals("\"Ăn \"\"phở\"\", trà đá Ghi chú\"", escaped)
    }

    @Test
    fun buildTransactionsCsv_formatsHeaderAndRows() {
        val items = listOf(
            TransactionHistoryItem(
                transactionId = 12,
                amount = 45000.0,
                type = "EXPENSE",
                note = "Cà phê \"Highlands\", Q1",
                transactionDate = "2026-12-15",
                transactionTime = "08:30",
                categoryName = "Ăn uống",
                walletName = "Vietcombank"
            )
        )

        val csv = CsvExportHelper.buildTransactionsCsv(items)
        val lines = csv.trimEnd('\n').split('\n')

        assertEquals(2, lines.size)
        assertEquals("Mã GD,Ngày,Giờ,Loại,Danh mục,Ví,Số tiền,Ghi chú", lines[0])
        assertTrue(lines[1].contains("12,2026-12-15,08:30,Chi tiêu,\"Ăn uống\",\"Vietcombank\",45000.0,\"Cà phê \"\"Highlands\"\", Q1\""))
    }
}
