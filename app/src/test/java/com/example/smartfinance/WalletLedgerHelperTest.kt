package com.example.smartfinance

import com.example.smartfinance.dao.TransactionHistoryItem
import com.example.smartfinance.models.Wallet
import com.example.smartfinance.utils.TransferValidationResult
import com.example.smartfinance.utils.WalletLedgerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletLedgerHelperTest {

    private val cashWallet = Wallet(walletId = 1, userId = 1, name = "Tiền mặt", iconName = "ic_wallet", balance = 500_000.0)
    private val bankWallet = Wallet(walletId = 2, userId = 1, name = "Vietcombank", iconName = "ic_bank", balance = 2_000_000.0)
    private val momoWallet = Wallet(walletId = 3, userId = 1, name = "Ví MoMo", iconName = "ic_wallet", balance = 350_000.0)

    private val sampleLedger = listOf(
        TransactionHistoryItem(1, 18_000_000.0, "INCOME", "Lương", "2026-12-01", "09:00", "Tiền lương", "Vietcombank"),
        TransactionHistoryItem(2, 45_000.0, "EXPENSE", "Cà phê", "2026-12-02", "08:15", "Ăn uống", "Tiền mặt"),
        TransactionHistoryItem(3, 120_000.0, "EXPENSE", "Đổ xăng", "2026-12-02", "17:30", "Đi lại", "Ví MoMo")
    )

    @Test
    fun calculateSummary_aggregatesBalancesAndLedgerTotals() {
        val summary = WalletLedgerHelper.calculateSummary(
            wallets = listOf(cashWallet, bankWallet, momoWallet),
            ledgerItems = sampleLedger
        )

        assertEquals(2_850_000.0, summary.totalBalance, 0.001)
        assertEquals(3, summary.walletCount)
        assertEquals(18_000_000.0, summary.totalIncome, 0.001)
        assertEquals(165_000.0, summary.totalExpense, 0.001)
        assertEquals(3, summary.transactionCount)
    }

    @Test
    fun filterLedgerItems_filtersByType() {
        val all = WalletLedgerHelper.filterLedgerItems(sampleLedger, "ALL")
        val income = WalletLedgerHelper.filterLedgerItems(sampleLedger, "INCOME")
        val expense = WalletLedgerHelper.filterLedgerItems(sampleLedger, "EXPENSE")

        assertEquals(3, all.size)
        assertEquals(1, income.size)
        assertEquals(2, expense.size)
        assertEquals("Lương", income.first().note)
    }

    @Test
    fun validateTransfer_rejectsSameWalletAndInsufficientBalance() {
        val sameWallet = WalletLedgerHelper.validateTransfer(cashWallet, cashWallet, 100_000.0)
        assertTrue(sameWallet is TransferValidationResult.Invalid)

        val zeroAmount = WalletLedgerHelper.validateTransfer(cashWallet, bankWallet, 0.0)
        assertTrue(zeroAmount is TransferValidationResult.Invalid)

        val overBalance = WalletLedgerHelper.validateTransfer(cashWallet, bankWallet, 900_000.0)
        assertTrue(overBalance is TransferValidationResult.Invalid)

        val valid = WalletLedgerHelper.validateTransfer(bankWallet, cashWallet, 500_000.0)
        assertTrue(valid is TransferValidationResult.Valid)
    }

    @Test
    fun resolveWalletEmoji_matchesExpectedIcons() {
        assertEquals("💵", WalletLedgerHelper.resolveWalletEmoji("Tiền mặt"))
        assertEquals("💳", WalletLedgerHelper.resolveWalletEmoji("Vietcombank"))
        assertEquals("📱", WalletLedgerHelper.resolveWalletEmoji("Ví MoMo"))
        assertEquals("👛", WalletLedgerHelper.resolveWalletEmoji("Quỹ dự phòng"))
    }
}
