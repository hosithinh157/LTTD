package com.example.smartfinance

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.smartfinance.adapters.NotificationGroupAdapter
import com.example.smartfinance.database.AppDatabase
import com.example.smartfinance.models.NotificationDateGroup
import com.example.smartfinance.models.NotificationItemUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationActivity : AppCompatActivity() {

    private lateinit var adapter: NotificationGroupAdapter
    private var allItems: List<NotificationItemUi> = emptyList()
    private var currentFilter = "ALL"
    private var searchKeyword = ""
    private var currentUserId = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notification)

        currentUserId = intent.getIntExtra("USER_ID", 1)

        val btnBack = findViewById<View>(R.id.btnBackNotification)
        val btnMarkAllRead = findViewById<TextView>(R.id.btnMarkAllRead)
        val edtSearch = findViewById<EditText>(R.id.edtSearchNotification)
        val chipAll = findViewById<TextView>(R.id.chipAll)
        val chipUnread = findViewById<TextView>(R.id.chipUnread)
        val chipBudget = findViewById<TextView>(R.id.chipBudget)
        val rvGroups = findViewById<RecyclerView>(R.id.rvNotificationGroups)
        val layoutEmpty = findViewById<LinearLayout>(R.id.layoutEmptyNotif)

        adapter = NotificationGroupAdapter { item ->
            if (!item.isRead) {
                item.isRead = true
                saveReadId(item.id)
                refreshUI(rvGroups, layoutEmpty)
            }
            AlertDialog.Builder(this)
                .setTitle(item.title)
                .setMessage(item.detailText)
                .setPositiveButton("Đóng", null)
                .show()
        }

        rvGroups.layoutManager = LinearLayoutManager(this)
        rvGroups.adapter = adapter

        btnBack.setOnClickListener { finish() }

        btnMarkAllRead.setOnClickListener {
            val readSet = getReadIds().toMutableSet()
            allItems.forEach {
                it.isRead = true
                readSet.add(it.id)
            }
            getSharedPreferences("SmartFinancePrefs", MODE_PRIVATE)
                .edit().putStringSet("READ_NOTIF_IDS", readSet).apply()
            refreshUI(rvGroups, layoutEmpty)
        }

        chipAll.setOnClickListener {
            currentFilter = "ALL"
            selectChip(chipAll, chipUnread, chipBudget)
            refreshUI(rvGroups, layoutEmpty)
        }
        chipUnread.setOnClickListener {
            currentFilter = "UNREAD"
            selectChip(chipUnread, chipAll, chipBudget)
            refreshUI(rvGroups, layoutEmpty)
        }
        chipBudget.setOnClickListener {
            currentFilter = "BUDGET"
            selectChip(chipBudget, chipAll, chipUnread)
            refreshUI(rvGroups, layoutEmpty)
        }

        edtSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchKeyword = s?.toString()?.trim()?.lowercase(Locale.getDefault()) ?: ""
                refreshUI(rvGroups, layoutEmpty)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        loadNotificationsFromExistingRoomDb(rvGroups, layoutEmpty)
    }

    private fun loadNotificationsFromExistingRoomDb(rv: RecyclerView, emptyView: View) {
        val dao = AppDatabase.getInstance(this).smartFinanceDao()
        val readIds = getReadIds()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val currentMonthStr = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

        lifecycleScope.launch(Dispatchers.IO) {
            // Dùng đúng các hàm đã có sẵn trong SmartFinanceDao.kt của bạn
            val userTransactions = dao.getAllTransactions().filter { it.userId == currentUserId }
            val wallets = dao.getWalletsByUser(currentUserId)

            val monthsToCheck = (userTransactions.map { it.transactionDate.take(7) } + currentMonthStr).distinct()
            val budgets = monthsToCheck.flatMap { month ->
                dao.getBudgetsByUserAndMonth(currentUserId, month)
            }

            val walletMap = wallets.associateBy { it.walletId }
            val categoryIds = (userTransactions.map { it.categoryId } + budgets.map { it.categoryId }).distinct()
            val categoryMap = categoryIds.mapNotNull { id ->
                dao.getCategoryById(id)?.let { id to it }
            }.toMap()

            val list = mutableListOf<NotificationItemUi>()

            // 1. Tạo thông báo từ bảng Transactions có sẵn
            for (tx in userTransactions) {
                val catName = categoryMap[tx.categoryId]?.name ?: "Giao dịch"
                val walletName = walletMap[tx.walletId]?.name ?: "Ví chính"
                val isExpense = tx.type == "EXPENSE"
                val amountFormatted = String.format(Locale.US, "%,.0f đ", tx.amount).replace(',', '.')
                val id = "TX_${tx.transactionId}"

                list.add(
                    NotificationItemUi(
                        id = id,
                        title = tx.note.ifBlank { catName },
                        subtitle = "$walletName • ${tx.transactionTime}",
                        rightValue = "${if (isExpense) "-" else "+"}$amountFormatted",
                        rightColorHex = if (isExpense) "#0F172A" else "#059669",
                        iconEmoji = if (isExpense) "🍴" else "💵",
                        iconBgHex = if (isExpense) "#FEF3C7" else "#DCFCE7",
                        dateKey = tx.transactionDate,
                        dateHeader = formatDateHeader(tx.transactionDate, todayStr),
                        timeSort = tx.transactionTime,
                        categoryType = "TRANSACTION",
                        detailText = "Danh mục: $catName\nVí: $walletName\nSố tiền: ${if (isExpense) "-" else "+"}$amountFormatted\nThời gian: ${tx.transactionTime} ngày ${tx.transactionDate}",
                        isRead = readIds.contains(id)
                    )
                )
            }

            // 2. Tạo thông báo theo dõi / cảnh báo từ bảng Budgets có sẵn
            for (b in budgets) {
                val catName = categoryMap[b.categoryId]?.name ?: "Ngân sách"
                val spent = userTransactions
                    .filter { it.type == "EXPENSE" && it.categoryId == b.categoryId && it.transactionDate.startsWith(b.month) }
                    .sumOf { it.amount }
                val percent = if (b.limitAmount > 0) ((spent / b.limitAmount) * 100).toInt() else 0
                val spentStr = String.format(Locale.US, "%,.0f đ", spent).replace(',', '.')
                val limitStr = String.format(Locale.US, "%,.0f đ", b.limitAmount).replace(',', '.')
                val id = "BUDGET_${b.categoryId}_${b.month}"
                val dateKey = "${b.month}-01"

                list.add(
                    NotificationItemUi(
                        id = id,
                        title = if (percent >= 80) "Cảnh báo ngân sách $catName" else "Ngân sách $catName (${b.month})",
                        subtitle = "Đã dùng $spentStr / $limitStr",
                        rightValue = "$percent%",
                        rightColorHex = if (percent >= 80) "#D97706" else "#059669",
                        iconEmoji = if (percent >= 80) "⚠️" else "🐷",
                        iconBgHex = if (percent >= 80) "#FEE2E2" else "#E0F2FE",
                        dateKey = dateKey,
                        dateHeader = formatDateHeader(dateKey, todayStr),
                        timeSort = "23:59",
                        categoryType = "BUDGET",
                        detailText = "Ngân sách: $catName\nKỳ: Tháng ${b.month}\nĐã chi: $spentStr / $limitStr ($percent%)",
                        isRead = readIds.contains(id)
                    )
                )
            }

            allItems = list.sortedWith(
                compareByDescending<NotificationItemUi> { it.dateKey }
                    .thenByDescending { it.timeSort }
            )

            withContext(Dispatchers.Main) {
                refreshUI(rv, emptyView)
            }
        }
    }

    private fun refreshUI(rv: RecyclerView, emptyView: View) {
        val tvUnreadSummary = findViewById<TextView>(R.id.tvUnreadSummary)
        val tvBudgetAlertSummary = findViewById<TextView>(R.id.tvBudgetAlertSummary)

        val unreadCount = allItems.count { !it.isRead }
        val budgetAlertCount = allItems.count { it.categoryType == "BUDGET" }
        tvUnreadSummary.text = "$unreadCount thông báo"
        tvBudgetAlertSummary.text = "$budgetAlertCount cảnh báo"

        val filtered = allItems.filter { item ->
            val matchChip = when (currentFilter) {
                "UNREAD" -> !item.isRead
                "BUDGET" -> item.categoryType == "BUDGET"
                else -> true
            }
            val matchSearch = searchKeyword.isEmpty() ||
                    item.title.lowercase(Locale.getDefault()).contains(searchKeyword) ||
                    item.subtitle.lowercase(Locale.getDefault()).contains(searchKeyword) ||
                    item.rightValue.lowercase(Locale.getDefault()).contains(searchKeyword)
            matchChip && matchSearch
        }

        val grouped = filtered
            .groupBy { it.dateHeader }
            .map { (header, items) -> NotificationDateGroup(header, items) }

        adapter.submitGroups(grouped)
        rv.visibility = if (grouped.isEmpty()) View.GONE else View.VISIBLE
        emptyView.visibility = if (grouped.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun formatDateHeader(yyyyMmDd: String, todayStr: String): String {
        if (yyyyMmDd == todayStr) return "HÔM NAY"
        val parts = yyyyMmDd.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else yyyyMmDd
    }

    private fun selectChip(selected: TextView, vararg others: TextView) {
        selected.setBackgroundResource(R.drawable.bg_pill_selected)
        selected.setTextColor(Color.WHITE)
        for (chip in others) {
            chip.setBackgroundResource(R.drawable.bg_pill_unselected)
            chip.setTextColor(Color.parseColor("#475569"))
        }
    }

    private fun getReadIds(): Set<String> =
        getSharedPreferences("SmartFinancePrefs", MODE_PRIVATE)
            .getStringSet("READ_NOTIF_IDS", emptySet()) ?: emptySet()

    private fun saveReadId(id: String) {
        val set = getReadIds().toMutableSet().apply { add(id) }
        getSharedPreferences("SmartFinancePrefs", MODE_PRIVATE)
            .edit().putStringSet("READ_NOTIF_IDS", set).apply()
    }
}