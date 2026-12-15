package com.example.smartfinance

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.smartfinance.adapters.HistoryGroupAdapter
import com.example.smartfinance.adapters.WalletCardAdapter
import com.example.smartfinance.dao.TransactionHistoryItem
import com.example.smartfinance.database.AppDatabase
import com.example.smartfinance.models.Wallet
import com.example.smartfinance.utils.NavigationUtils
import com.example.smartfinance.utils.TransferValidationResult
import com.example.smartfinance.utils.WalletLedgerHelper
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class WalletActivity : AppCompatActivity() {

    private var currentUserId = -1
    private var selectedWalletId: Int? = null
    private var currentTypeFilter = "ALL" // "ALL", "INCOME", "EXPENSE"
    private var isBalanceVisible = true
    private var totalBalanceText = "0 đ"

    private var currentWallets: List<Wallet> = emptyList()
    private var scopedLedgerItems: List<TransactionHistoryItem> = emptyList()

    private lateinit var walletCardAdapter: WalletCardAdapter
    private lateinit var ledgerAdapter: HistoryGroupAdapter

    private lateinit var tvTotalWalletBalance: TextView
    private lateinit var ivToggleWalletTotal: ImageView
    private lateinit var tvWalletCountBadge: TextView
    private lateinit var tvWalletLedgerIncome: TextView
    private lateinit var tvWalletLedgerExpense: TextView
    private lateinit var tvSelectedWalletScope: TextView
    private lateinit var btnShowAllWallets: TextView
    private lateinit var chipLedgerAll: TextView
    private lateinit var chipLedgerIncome: TextView
    private lateinit var chipLedgerExpense: TextView
    private lateinit var layoutEmptyWalletLedger: LinearLayout
    private lateinit var rvWalletLedger: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wallet)

        currentUserId = intent.getIntExtra("USER_ID", -1)
        NavigationUtils.setupNavigation(this, currentUserId, "WALLET")

        bindViews()
        setupRecyclerViews()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        if (currentUserId == -1) {
            val dao = AppDatabase.getInstance(this).smartFinanceDao()
            lifecycleScope.launch(Dispatchers.IO) {
                val user = dao.getFirstUser()
                if (user != null) {
                    currentUserId = user.userId
                    withContext(Dispatchers.Main) {
                        NavigationUtils.setupNavigation(this@WalletActivity, currentUserId, "WALLET")
                        loadWalletLedgerData()
                    }
                }
            }
        } else {
            loadWalletLedgerData()
        }
    }

    private fun bindViews() {
        tvTotalWalletBalance = findViewById(R.id.tvTotalWalletBalance)
        ivToggleWalletTotal = findViewById(R.id.ivToggleWalletTotal)
        tvWalletCountBadge = findViewById(R.id.tvWalletCountBadge)
        tvWalletLedgerIncome = findViewById(R.id.tvWalletLedgerIncome)
        tvWalletLedgerExpense = findViewById(R.id.tvWalletLedgerExpense)
        tvSelectedWalletScope = findViewById(R.id.tvSelectedWalletScope)
        btnShowAllWallets = findViewById(R.id.btnShowAllWallets)
        chipLedgerAll = findViewById(R.id.chipLedgerAll)
        chipLedgerIncome = findViewById(R.id.chipLedgerIncome)
        chipLedgerExpense = findViewById(R.id.chipLedgerExpense)
        layoutEmptyWalletLedger = findViewById(R.id.layoutEmptyWalletLedger)
        rvWalletLedger = findViewById(R.id.rvWalletLedger)
    }

    private fun setupRecyclerViews() {
        val rvWalletCards = findViewById<RecyclerView>(R.id.rvWalletCards)
        walletCardAdapter = WalletCardAdapter(
            wallets = emptyList(),
            selectedWalletId = selectedWalletId,
            onWalletClick = { wallet ->
                selectedWalletId = if (selectedWalletId == wallet.walletId) null else wallet.walletId
                loadWalletLedgerData()
            },
            onEditWalletClick = { wallet ->
                showWalletBottomSheet(wallet)
            }
        )
        rvWalletCards.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvWalletCards.adapter = walletCardAdapter

        ledgerAdapter = HistoryGroupAdapter(emptyList()) { selectedItem ->
            showTransactionDetailBottomSheet(selectedItem)
        }
        rvWalletLedger.layoutManager = LinearLayoutManager(this)
        rvWalletLedger.adapter = ledgerAdapter
    }

    private fun setupListeners() {
        findViewById<View>(R.id.ivBackWallet).setOnClickListener { finish() }

        findViewById<View>(R.id.ivNotification).setOnClickListener {
            val targetUserId = if (currentUserId != -1) currentUserId else 1
            val intent = Intent(this, NotificationActivity::class.java)
            intent.putExtra("USER_ID", targetUserId)
            startActivity(intent)
        }

        ivToggleWalletTotal.setOnClickListener {
            isBalanceVisible = !isBalanceVisible
            renderTotalBalance()
        }

        findViewById<View>(R.id.btnAddWalletLedger).setOnClickListener {
            showWalletBottomSheet(null)
        }

        findViewById<View>(R.id.btnTransferWallet).setOnClickListener {
            showTransferBottomSheet()
        }

        btnShowAllWallets.setOnClickListener {
            if (selectedWalletId != null) {
                selectedWalletId = null
                loadWalletLedgerData()
            }
        }

        chipLedgerAll.setOnClickListener { selectTypeFilter("ALL") }
        chipLedgerIncome.setOnClickListener { selectTypeFilter("INCOME") }
        chipLedgerExpense.setOnClickListener { selectTypeFilter("EXPENSE") }

        findViewById<View>(R.id.btnQuickAddFromWallet).setOnClickListener {
            val intent = Intent(this, AddTransactionActivity::class.java)
            intent.putExtra("USER_ID", currentUserId)
            startActivity(intent)
        }
    }

    private fun selectTypeFilter(typeFilter: String) {
        currentTypeFilter = typeFilter
        val activeChip = when (typeFilter) {
            "INCOME" -> chipLedgerIncome
            "EXPENSE" -> chipLedgerExpense
            else -> chipLedgerAll
        }
        val inactiveColor = ContextCompat.getColor(this, R.color.text_body)
        listOf(chipLedgerAll, chipLedgerIncome, chipLedgerExpense).forEach { chip ->
            if (chip == activeChip) {
                chip.setBackgroundResource(R.drawable.bg_pill_selected)
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_pill_unselected)
                chip.setTextColor(inactiveColor)
            }
        }
        renderFilteredLedger()
    }

    private fun loadWalletLedgerData() {
        if (currentUserId == -1) return
        val dao = AppDatabase.getInstance(this).smartFinanceDao()

        lifecycleScope.launch(Dispatchers.IO) {
            val wallets = dao.getWalletsByUser(currentUserId)
            // Nếu ví đang lọc đã bị xóa trước đó, tự động quay về xem tất cả ví
            val activeSelectedWallet = wallets.find { it.walletId == selectedWalletId }
            if (selectedWalletId != null && activeSelectedWallet == null) {
                selectedWalletId = null
            }

            val ledgerItems = if (selectedWalletId != null) {
                dao.getTransactionsHistoryByWallet(currentUserId, selectedWalletId!!)
            } else {
                dao.getTransactionsHistoryByUser(currentUserId)
            }

            val summary = WalletLedgerHelper.calculateSummary(wallets, ledgerItems)

            withContext(Dispatchers.Main) {
                currentWallets = wallets
                scopedLedgerItems = ledgerItems

                totalBalanceText = "${WalletLedgerHelper.formatCurrency(summary.totalBalance)} đ"
                renderTotalBalance()

                tvWalletCountBadge.text = "${summary.walletCount} ví"
                tvWalletLedgerIncome.text = "Thu: +${WalletLedgerHelper.formatCurrency(summary.totalIncome)} đ"
                tvWalletLedgerExpense.text = "Chi: -${WalletLedgerHelper.formatCurrency(summary.totalExpense)} đ"

                if (activeSelectedWallet != null) {
                    tvSelectedWalletScope.text = "Ví: ${activeSelectedWallet.name}"
                    btnShowAllWallets.setBackgroundResource(R.drawable.bg_pill_unselected)
                    btnShowAllWallets.setTextColor(ContextCompat.getColor(this@WalletActivity, R.color.text_body))
                } else {
                    tvSelectedWalletScope.text = "Tất cả ví"
                    btnShowAllWallets.setBackgroundResource(R.drawable.bg_pill_selected)
                    btnShowAllWallets.setTextColor(Color.WHITE)
                }

                walletCardAdapter.updateData(wallets, selectedWalletId)
                renderFilteredLedger()
            }
        }
    }

    private fun renderTotalBalance() {
        if (isBalanceVisible) {
            tvTotalWalletBalance.text = totalBalanceText
            ivToggleWalletTotal.setImageResource(R.drawable.ic_eye_open)
        } else {
            tvTotalWalletBalance.text = "•••••••• đ"
            ivToggleWalletTotal.setImageResource(R.drawable.ic_eye_off)
        }
    }

    private fun renderFilteredLedger() {
        val filtered = WalletLedgerHelper.filterLedgerItems(scopedLedgerItems, currentTypeFilter)
        ledgerAdapter.submitTransactions(filtered)
        if (filtered.isEmpty()) {
            layoutEmptyWalletLedger.visibility = View.VISIBLE
            rvWalletLedger.visibility = View.GONE
        } else {
            layoutEmptyWalletLedger.visibility = View.GONE
            rvWalletLedger.visibility = View.VISIBLE
        }
    }

    private fun showWalletBottomSheet(existingWallet: Wallet?) {
        if (currentUserId == -1) return
        val bottomSheetDialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_wallet, null)
        bottomSheetDialog.setContentView(view)

        val tvTitle = view.findViewById<TextView>(R.id.tvWalletSheetTitle)
        val edtName = view.findViewById<EditText>(R.id.edtWalletName)
        val edtBalance = view.findViewById<EditText>(R.id.edtWalletBalance)
        val btnSave = view.findViewById<Button>(R.id.btnSaveWallet)
        val btnDelete = view.findViewById<Button>(R.id.btnDeleteWallet)

        if (existingWallet != null) {
            tvTitle.text = "Sửa ví"
            edtName.setText(existingWallet.name)
            edtBalance.setText(existingWallet.balance.toLong().toString())
            btnDelete.visibility = View.VISIBLE
        }

        btnDelete.setOnClickListener {
            existingWallet?.let { wallet ->
                AlertDialog.Builder(this)
                    .setTitle("Xóa ví \"${wallet.name}\"")
                    .setMessage("Xóa ví này cũng sẽ xóa toàn bộ giao dịch liên quan trong sổ quỹ. Bạn có chắc chắn muốn xóa?")
                    .setPositiveButton("Xóa") { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            AppDatabase.getInstance(this@WalletActivity).smartFinanceDao()
                                .deleteWallet(wallet.walletId)
                            withContext(Dispatchers.Main) {
                                if (selectedWalletId == wallet.walletId) {
                                    selectedWalletId = null
                                }
                                bottomSheetDialog.dismiss()
                                Toast.makeText(this@WalletActivity, "Đã xóa ví ${wallet.name}", Toast.LENGTH_SHORT).show()
                                loadWalletLedgerData()
                            }
                        }
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        btnSave.setOnClickListener {
            val name = edtName.text.toString().trim()
            val balanceStr = edtBalance.text.toString().trim()
            if (name.isEmpty() || balanceStr.isEmpty()) {
                Toast.makeText(this, "Vui lòng điền đủ tên ví và số dư", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val balance = balanceStr.toDoubleOrNull()
            if (balance == null || balance < 0) {
                Toast.makeText(this, "Số dư không hợp lệ", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(this@WalletActivity).smartFinanceDao()
                if (existingWallet != null) {
                    dao.updateWallet(existingWallet.copy(name = name, balance = balance))
                } else {
                    dao.insertWallet(
                        Wallet(
                            userId = currentUserId,
                            name = name,
                            iconName = "ic_wallet",
                            balance = balance
                        )
                    )
                }
                withContext(Dispatchers.Main) {
                    bottomSheetDialog.dismiss()
                    Toast.makeText(
                        this@WalletActivity,
                        if (existingWallet != null) "Đã cập nhật ví" else "Đã thêm ví mới",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadWalletLedgerData()
                }
            }
        }
        bottomSheetDialog.show()
    }

    private fun showTransferBottomSheet() {
        if (currentWallets.size < 2) {
            Toast.makeText(this, "Bạn cần có ít nhất 2 ví để thực hiện chuyển tiền", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_wallet_transfer, null)
        dialog.setContentView(view)

        val spinnerSource = view.findViewById<Spinner>(R.id.spinnerSourceWallet)
        val spinnerTarget = view.findViewById<Spinner>(R.id.spinnerTargetWallet)
        val edtAmount = view.findViewById<EditText>(R.id.edtTransferAmount)
        val btnCancel = view.findViewById<Button>(R.id.btnCancelTransfer)
        val btnConfirm = view.findViewById<Button>(R.id.btnConfirmTransfer)

        val walletLabels = currentWallets.map {
            "${it.name} (${WalletLedgerHelper.formatCurrency(it.balance)} đ)"
        }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, walletLabels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerSource.adapter = spinnerAdapter
        spinnerTarget.adapter = spinnerAdapter

        // Tự động chọn sẵn ví nguồn nếu đang lọc theo 1 ví cụ thể
        val defaultSourceIndex = selectedWalletId?.let { id ->
            currentWallets.indexOfFirst { it.walletId == id }.takeIf { it >= 0 }
        } ?: 0
        val defaultTargetIndex = if (defaultSourceIndex == 0) 1 else 0
        spinnerSource.setSelection(defaultSourceIndex)
        spinnerTarget.setSelection(defaultTargetIndex)

        fun addQuickTransferAmount(delta: Long) {
            val current = edtAmount.text.toString().toLongOrNull() ?: 0L
            val next = current + delta
            edtAmount.setText(next.toString())
            edtAmount.setSelection(edtAmount.text.length)
        }

        view.findViewById<View>(R.id.btnTransfer100k).setOnClickListener { addQuickTransferAmount(100_000) }
        view.findViewById<View>(R.id.btnTransfer500k).setOnClickListener { addQuickTransferAmount(500_000) }
        view.findViewById<View>(R.id.btnTransfer1m).setOnClickListener { addQuickTransferAmount(1_000_000) }

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnConfirm.setOnClickListener {
            val sourceWallet = currentWallets.getOrNull(spinnerSource.selectedItemPosition)
            val targetWallet = currentWallets.getOrNull(spinnerTarget.selectedItemPosition)
            val amount = edtAmount.text.toString().trim().toDoubleOrNull() ?: 0.0

            when (val validation = WalletLedgerHelper.validateTransfer(sourceWallet, targetWallet, amount)) {
                is TransferValidationResult.Invalid -> {
                    Toast.makeText(this, validation.message, Toast.LENGTH_SHORT).show()
                }
                is TransferValidationResult.Valid -> {
                    val src = sourceWallet!!
                    val dst = targetWallet!!
                    lifecycleScope.launch(Dispatchers.IO) {
                        val dao = AppDatabase.getInstance(this@WalletActivity).smartFinanceDao()
                        dao.transferBetweenWallets(src.walletId, dst.walletId, amount)
                        withContext(Dispatchers.Main) {
                            dialog.dismiss()
                            Toast.makeText(
                                this@WalletActivity,
                                "Đã chuyển ${WalletLedgerHelper.formatCurrency(amount)} đ từ ${src.name} sang ${dst.name}",
                                Toast.LENGTH_SHORT
                            ).show()
                            loadWalletLedgerData()
                        }
                    }
                }
            }
        }

        dialog.show()
    }

    private fun showTransactionDetailBottomSheet(item: TransactionHistoryItem) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_transaction_detail, null)
        dialog.setContentView(view)

        val btnClose = view.findViewById<TextView>(R.id.btnCloseDetail)
        val tvIcon = view.findViewById<TextView>(R.id.tvDetailIcon)
        val tvBadgeType = view.findViewById<TextView>(R.id.tvDetailBadgeType)
        val tvAmount = view.findViewById<TextView>(R.id.tvDetailAmount)
        val tvCategory = view.findViewById<TextView>(R.id.tvDetailCategory)
        val tvWallet = view.findViewById<TextView>(R.id.tvDetailWallet)
        val tvDateTime = view.findViewById<TextView>(R.id.tvDetailDateTime)
        val tvNote = view.findViewById<TextView>(R.id.tvDetailNote)
        val tvCode = view.findViewById<TextView>(R.id.tvDetailCode)
        val btnDelete = view.findViewById<Button>(R.id.btnDeleteTransaction)

        val formattedMoney = WalletLedgerHelper.formatCurrency(item.amount)
        tvCategory.text = item.categoryName
        tvWallet.text = item.walletName
        tvNote.text = item.note.ifEmpty { item.categoryName }
        tvCode.text = String.format(Locale.US, "#SF-%04d", item.transactionId)

        val displayDate = try {
            val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val sdfOut = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            sdfOut.format(sdfIn.parse(item.transactionDate)!!)
        } catch (e: Exception) {
            item.transactionDate
        }
        tvDateTime.text = "$displayDate • ${item.transactionTime}"

        if (item.type == "INCOME") {
            tvBadgeType.text = "Khoản thu"
            tvBadgeType.setBackgroundResource(R.drawable.bg_pill_income)
            tvAmount.text = "+$formattedMoney đ"
            tvAmount.setTextColor(Color.parseColor("#066843"))
            tvIcon.text = "💵"
            tvIcon.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#DCFCE7"))
        } else {
            tvBadgeType.text = "Khoản chi"
            tvBadgeType.setBackgroundResource(R.drawable.bg_pill_expense)
            tvAmount.text = "-$formattedMoney đ"
            tvAmount.setTextColor(Color.parseColor("#B91C1C"))
            tvIcon.text = "💸"
            tvIcon.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FEE2E2"))
        }

        btnClose.setOnClickListener { dialog.dismiss() }

        btnDelete.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Xóa giao dịch")
                .setMessage("Bạn có chắc muốn xóa giao dịch \"${item.note}\" không? Số dư ví sẽ được tự động cập nhật lại.")
                .setPositiveButton("Xóa") { _, _ ->
                    val dao = AppDatabase.getInstance(this).smartFinanceDao()
                    lifecycleScope.launch(Dispatchers.IO) {
                        val rawTrans = dao.getTransactionById(item.transactionId)
                        if (rawTrans != null) {
                            val revertDelta = if (rawTrans.type == "INCOME") -rawTrans.amount else rawTrans.amount
                            dao.updateWalletBalance(rawTrans.walletId, revertDelta)
                            dao.deleteTransactionById(rawTrans.transactionId)
                        }
                        withContext(Dispatchers.Main) {
                            dialog.dismiss()
                            Toast.makeText(this@WalletActivity, "Đã xóa giao dịch", Toast.LENGTH_SHORT).show()
                            loadWalletLedgerData()
                        }
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        dialog.show()
    }
}
