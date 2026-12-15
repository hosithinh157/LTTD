package com.example.smartfinance

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.smartfinance.adapters.TransactionAdapter
import com.example.smartfinance.database.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

import com.example.smartfinance.utils.NavigationUtils

class MainActivity : AppCompatActivity() {

    private var isBalanceVisible = true
    private var currentBalanceText = "0 đ"
    private lateinit var adapter: TransactionAdapter
    private var currentUserId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentUserId = intent.getIntExtra("USER_ID", -1)
        NavigationUtils.setupNavigation(this, currentUserId, "HOME")

        val tvAvailableBalance = findViewById<TextView>(R.id.tvAvailableBalance)
        val ivToggleBalance = findViewById<ImageView>(R.id.ivToggleBalance)
        val rvRecentTransactions = findViewById<RecyclerView>(R.id.rvRecentTransactions)

        val tvCurrentMonth = findViewById<TextView>(R.id.tvCurrentMonth)
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1 // Calendar.MONTH tính từ 0 nên phải + 1
        tvCurrentMonth.text = "📅 Tháng $currentMonth"

        val tvBudgetTitle = findViewById<TextView>(R.id.tvBudgetTitle)
        tvBudgetTitle.text = "Ngân sách tháng $currentMonth"

        val ivNotification = findViewById<View>(R.id.ivNotification)
        ivNotification.setOnClickListener {
            val intent = Intent(this, NotificationActivity::class.java)
            intent.putExtra("USER_ID", this.currentUserId)
            startActivity(intent)
        }

        // Cấu hình RecyclerView
        adapter = TransactionAdapter(emptyList())
        rvRecentTransactions.layoutManager = LinearLayoutManager(this)
        rvRecentTransactions.adapter = adapter

        // Nút ẩn/hiện số dư khả dụng
        ivToggleBalance.setOnClickListener {
            isBalanceVisible = !isBalanceVisible
            if (isBalanceVisible) {
                tvAvailableBalance.text = currentBalanceText
                ivToggleBalance.setImageResource(R.drawable.ic_eye_open)
            } else {
                tvAvailableBalance.text = "•••••••• đ"
                ivToggleBalance.setImageResource(R.drawable.ic_eye_off)
            }
        }

        findViewById<View>(R.id.tvSeeAllTransactions).setOnClickListener {
            val intent = Intent(this, HistoryActivity::class.java)
            intent.putExtra("USER_ID", this.currentUserId)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnQuickWallets).setOnClickListener {
            val intent = Intent(this, WalletActivity::class.java)
            intent.putExtra("USER_ID", this.currentUserId)
            startActivity(intent)
        }

        // Nút Đặt ngân sách trên Dashboard
        findViewById<View>(R.id.btnQuickBudget).setOnClickListener {
            val intent = Intent(this, BudgetActivity::class.java)
            intent.putExtra("USER_ID", this.currentUserId)
            startActivity(intent)
        }

        // Nút Báo cáo trên Dashboard
        findViewById<View>(R.id.btnQuickReport).setOnClickListener {
            val intent = Intent(this, ReportActivity::class.java)
            intent.putExtra("USER_ID", this.currentUserId)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        loadDashboardData()
    }

    private fun loadDashboardData() {
        val tvGreeting = findViewById<TextView>(R.id.tvGreeting)
        val tvAvailableBalance = findViewById<TextView>(R.id.tvAvailableBalance)
        val tvTotalIncome = findViewById<TextView>(R.id.tvTotalIncome)
        val tvTotalExpense = findViewById<TextView>(R.id.tvTotalExpense)
        val tvBudgetPercent = findViewById<TextView>(R.id.tvBudgetPercent)
        val progressBudget = findViewById<ProgressBar>(R.id.progressBudget)
        val tvBudgetSpent = findViewById<TextView>(R.id.tvBudgetSpent)
        val tvBudgetRemaining = findViewById<TextView>(R.id.tvBudgetRemaining)

        val dao = AppDatabase.getInstance(this).smartFinanceDao()
        val targetMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

        lifecycleScope.launch(Dispatchers.IO) {
            val user = if (this@MainActivity.currentUserId != -1) {
                dao.getUserById(this@MainActivity.currentUserId)
            } else {
                dao.getFirstUser()
            }
            val resolvedUserId = user?.userId ?: -1

            val totalIncome = if (resolvedUserId != -1) {
                dao.getTotalByMonthAndUser(resolvedUserId, "INCOME", targetMonth)
            } else 0.0
            val totalExpense = if (resolvedUserId != -1) {
                dao.getTotalByMonthAndUser(resolvedUserId, "EXPENSE", targetMonth)
            } else 0.0
            val totalBudget = if (resolvedUserId != -1) {
                dao.getTotalBudgetByMonthAndUser(resolvedUserId, targetMonth).let { if (it > 0) it else 12000000.0 }
            } else 12000000.0
            val recentList = if (resolvedUserId != -1) {
                dao.getRecentTransactionsWithCategoryByUser(resolvedUserId)
            } else emptyList()
            val wallets = if (resolvedUserId != -1) {
                dao.getWalletsByUser(resolvedUserId)
            } else emptyList()

            val availableBalance = if (wallets.isNotEmpty()) {
                wallets.sumOf { it.balance }
            } else {
                totalIncome - totalExpense
            }
            val remainingBudget = (totalBudget - totalExpense).coerceAtLeast(0.0)
            val budgetPercent = ((totalExpense / totalBudget) * 100).coerceIn(0.0, 100.0)

            withContext(Dispatchers.Main) {
                if (resolvedUserId != -1 && this@MainActivity.currentUserId != resolvedUserId) {
                    this@MainActivity.currentUserId = resolvedUserId
                    NavigationUtils.setupNavigation(this@MainActivity, resolvedUserId, "HOME")
                }

                tvGreeting.text = "Chào ${user?.name ?: "Mai Anh"} 👋"
                currentBalanceText = "${formatCurrency(availableBalance)} đ"
                if (isBalanceVisible) {
                    tvAvailableBalance.text = currentBalanceText
                }

                tvTotalIncome.text = "↓  +${formatCurrency(totalIncome)} đ"
                tvTotalExpense.text = "↑  -${formatCurrency(totalExpense)} đ"

                tvBudgetPercent.text = String.format(Locale.US, "%.1f%%", budgetPercent)
                progressBudget.progress = budgetPercent.toInt()
                tvBudgetSpent.text = "Đã chi: ${formatCurrency(totalExpense)} đ"
                tvBudgetRemaining.text = "Còn lại: ${formatCurrency(remainingBudget)} đ"

                adapter.updateData(recentList)
            }
        }
    }

    private fun formatCurrency(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
            groupingSeparator = '.'
        }
        return DecimalFormat("#,###", symbols).format(amount)
    }
}