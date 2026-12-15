package com.example.smartfinance.utils

import com.example.smartfinance.dao.TransactionHistoryItem
import com.example.smartfinance.models.Wallet
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class WalletLedgerSummary(
    val totalBalance: Double,
    val walletCount: Int,
    val totalIncome: Double,
    val totalExpense: Double,
    val transactionCount: Int
)

sealed class TransferValidationResult {
    data object Valid : TransferValidationResult()
    data class Invalid(val message: String) : TransferValidationResult()
}

/**
 * Bộ xử lý nghiệp vụ Sổ quỹ ví: tổng hợp số dư, lọc dòng tiền và kiểm tra chuyển tiền nội bộ.
 */
object WalletLedgerHelper {

    fun calculateSummary(
        wallets: List<Wallet>,
        ledgerItems: List<TransactionHistoryItem>
    ): WalletLedgerSummary {
        val totalBalance = wallets.sumOf { it.balance }
        val totalIncome = ledgerItems.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpense = ledgerItems.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        return WalletLedgerSummary(
            totalBalance = totalBalance,
            walletCount = wallets.size,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            transactionCount = ledgerItems.size
        )
    }

    fun filterLedgerItems(
        items: List<TransactionHistoryItem>,
        typeFilter: String
    ): List<TransactionHistoryItem> {
        return when (typeFilter) {
            "INCOME" -> items.filter { it.type == "INCOME" }
            "EXPENSE" -> items.filter { it.type == "EXPENSE" }
            else -> items
        }
    }

    fun validateTransfer(
        sourceWallet: Wallet?,
        targetWallet: Wallet?,
        amount: Double
    ): TransferValidationResult {
        if (sourceWallet == null || targetWallet == null) {
            return TransferValidationResult.Invalid("Vui lòng chọn đầy đủ ví nguồn và ví đích")
        }
        if (sourceWallet.walletId == targetWallet.walletId) {
            return TransferValidationResult.Invalid("Ví nguồn và ví đích phải khác nhau")
        }
        if (amount <= 0.0) {
            return TransferValidationResult.Invalid("Số tiền chuyển phải lớn hơn 0")
        }
        if (amount > sourceWallet.balance) {
            return TransferValidationResult.Invalid("Số dư ví nguồn không đủ để thực hiện chuyển tiền")
        }
        return TransferValidationResult.Valid
    }

    fun resolveWalletEmoji(walletName: String): String {
        val lower = walletName.lowercase(Locale.forLanguageTag("vi-VN"))
        return when {
            lower.contains("tiền mặt") || lower.contains("cash") -> "💵"
            lower.contains("momo") || lower.contains("zalo") || lower.contains("vnpay") -> "📱"
            lower.contains("bank") || lower.contains("thẻ") || lower.contains("vietcom") ||
                lower.contains("techcom") || lower.contains("bidv") || lower.contains("mb") ||
                lower.contains("acb") -> "💳"
            else -> "👛"
        }
    }

    fun formatCurrency(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
            groupingSeparator = '.'
        }
        return DecimalFormat("#,###", symbols).format(amount)
    }
}
