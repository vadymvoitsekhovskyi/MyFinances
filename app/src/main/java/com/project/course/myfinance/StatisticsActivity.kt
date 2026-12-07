package com.project.course.myfinance

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.project.course.myfinance.models.Transaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import android.content.Intent
import android.widget.ImageButton
import android.app.DatePickerDialog
import androidx.appcompat.app.AlertDialog

class StatisticsActivity : BaseNetworkActivity() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val kyivTz = TimeZone.getTimeZone("Europe/Kyiv")
    private var allTransactions: List<Transaction> = emptyList()
    private var selectedPeriod = "today"
    private var selectedYear = Calendar.getInstance(kyivTz).get(Calendar.YEAR)
    private lateinit var btnPeriodToday: Button
    private lateinit var btnPeriodYesterday: Button
    private lateinit var btnPeriod7Days: Button
    private lateinit var btnPeriod30Days: Button
    private lateinit var btnPeriodMonth: Button
    private lateinit var btnPeriodYear: Button
    private lateinit var btnPeriodAll: Button
    private lateinit var tvReportPeriodTitle: TextView
    private lateinit var tvReportIncome: TextView
    private lateinit var tvReportExpense: TextView
    private lateinit var tvReportNet: TextView
    private lateinit var tvReportAvgDaily: TextView
    private lateinit var cardTrend: CardView
    private lateinit var ivTrendArrow: ImageView
    private lateinit var tvTrendText: TextView
    private lateinit var cardIncomePie: CardView
    private lateinit var cardExpensePie: CardView
    private lateinit var incomePieChart: PieChart
    private lateinit var expensePieChart: PieChart
    private lateinit var layoutIncomeBreakdown: LinearLayout
    private lateinit var layoutExpenseBreakdown: LinearLayout
    private lateinit var barChart: BarChart
    private lateinit var tvSelectedDayInfo: TextView
    private lateinit var yearlyBarChart: BarChart
    private lateinit var tvSelectedYear: TextView
    private lateinit var tvSelectedMonthInfo: TextView
    private lateinit var progressBar: ProgressBar
    private var currentUsdRate: Double = 0.0
    private var currentEurRate: Double = 0.0
    private lateinit var btnPeriodCustomDate: Button
    private lateinit var tvReportBalance: TextView
    private var selectedCustomDateMillis: Long? = null
    private var isRecordedBalanceVisible = false
    private var recordedBalance = 0.0
    private lateinit var btnPeriodSalary: Button
    private lateinit var cardSalaryCycle: CardView
    private lateinit var tvSalaryCycleSubtitle: TextView
    private lateinit var btnSalaryHistory: TextView
    private lateinit var tvSalaryReceivedAmount: TextView
    private lateinit var tvSalarySpentAmount: TextView
    private lateinit var tvSalaryDiffStatus: TextView
    private lateinit var viewSalaryProgressFill: View
    private lateinit var viewSalaryProgressEmpty: View
    private var selectedSalaryTransactionId: String? = null

    private data class PeriodReportData(
        val transactions: List<Transaction>,
        val daysCount: Int,
        val periodEndMillis: Long
    )

    override fun onNetworkRestored() {
        if (allTransactions.isEmpty()) loadData()
    }

    private val expensePalette = listOf(
        Color.parseColor("#B71C1C"),
        Color.parseColor("#D84315"),
        Color.parseColor("#EF6C00"),
        Color.parseColor("#F9A825"),
        Color.parseColor("#6A1B9A"),
        Color.parseColor("#283593"),
        Color.parseColor("#00838F"),
        Color.parseColor("#4E342E"),
        Color.parseColor("#37474F"),
        Color.parseColor("#AD1457")
    )

    private val incomePalette = listOf(
        Color.parseColor("#1B5E20"),
        Color.parseColor("#2E7D32"),
        Color.parseColor("#00695C"),
        Color.parseColor("#0277BD"),
        Color.parseColor("#558B2F"),
        Color.parseColor("#1565C0"),
        Color.parseColor("#00838F"),
        Color.parseColor("#4527A0")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_statistics)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        currentUsdRate = intent.getDoubleExtra("EXTRA_USD_RATE", 0.0)
        currentEurRate = intent.getDoubleExtra("EXTRA_EUR_RATE", 0.0)
        val currentUsdBuy = intent.getDoubleExtra("EXTRA_USD_BUY", 0.0)
        val currentUsdSell = intent.getDoubleExtra("EXTRA_USD_SELL", 0.0)
        val currentEurBuy = intent.getDoubleExtra("EXTRA_EUR_BUY", 0.0)
        val currentEurSell = intent.getDoubleExtra("EXTRA_EUR_SELL", 0.0)

        findViewById<ImageButton>(R.id.btnCurrency).setOnClickListener {
            val currencyIntent = Intent(this, CurrencyActivity::class.java).apply {
                putExtra("EXTRA_USD_RATE", currentUsdRate)
                putExtra("EXTRA_EUR_RATE", currentEurRate)
                putExtra("EXTRA_USD_BUY", currentUsdBuy)
                putExtra("EXTRA_USD_SELL", currentUsdSell)
                putExtra("EXTRA_EUR_BUY", currentEurBuy)
                putExtra("EXTRA_EUR_SELL", currentEurSell)
            }
            startActivity(currencyIntent)
        }

        btnPeriodToday = findViewById(R.id.btnPeriodToday)
        btnPeriodYesterday = findViewById(R.id.btnPeriodYesterday)
        btnPeriodSalary = findViewById(R.id.btnPeriodSalary)
        cardSalaryCycle = findViewById(R.id.cardSalaryCycle)
        tvSalaryCycleSubtitle = findViewById(R.id.tvSalaryCycleSubtitle)
        btnSalaryHistory = findViewById(R.id.btnSalaryHistory)
        tvSalaryReceivedAmount = findViewById(R.id.tvSalaryReceivedAmount)
        tvSalarySpentAmount = findViewById(R.id.tvSalarySpentAmount)
        tvSalaryDiffStatus = findViewById(R.id.tvSalaryDiffStatus)
        viewSalaryProgressFill = findViewById(R.id.viewSalaryProgressFill)
        viewSalaryProgressEmpty = findViewById(R.id.viewSalaryProgressEmpty)
        btnPeriod7Days = findViewById(R.id.btnPeriod7Days)
        btnPeriod30Days = findViewById(R.id.btnPeriod30Days)
        btnPeriodMonth = findViewById(R.id.btnPeriodMonth)
        btnPeriodYear = findViewById(R.id.btnPeriodYear)
        btnPeriodAll = findViewById(R.id.btnPeriodAll)

        tvReportPeriodTitle = findViewById(R.id.tvReportPeriodTitle)
        btnPeriodCustomDate = findViewById(R.id.btnPeriodCustomDate)
        tvReportBalance = findViewById(R.id.tvReportBalance)

        tvReportBalance.setOnClickListener {
            isRecordedBalanceVisible = !isRecordedBalanceVisible
            updateRecordedBalanceUI()
        }

        tvReportIncome = findViewById(R.id.tvReportIncome)
        tvReportExpense = findViewById(R.id.tvReportExpense)
        tvReportNet = findViewById(R.id.tvReportNet)
        tvReportAvgDaily = findViewById(R.id.tvReportAvgDaily)

        cardTrend = findViewById(R.id.cardTrend)
        ivTrendArrow = findViewById(R.id.ivTrendArrow)
        tvTrendText = findViewById(R.id.tvTrendText)

        cardIncomePie = findViewById(R.id.cardIncomePie)
        cardExpensePie = findViewById(R.id.cardExpensePie)
        incomePieChart = findViewById(R.id.incomePieChart)
        expensePieChart = findViewById(R.id.expensePieChart)
        layoutIncomeBreakdown = findViewById(R.id.layoutIncomeBreakdown)
        layoutExpenseBreakdown = findViewById(R.id.layoutExpenseBreakdown)

        barChart = findViewById(R.id.barChart)
        tvSelectedDayInfo = findViewById(R.id.tvSelectedDayInfo)

        yearlyBarChart = findViewById(R.id.yearlyBarChart)
        tvSelectedYear = findViewById(R.id.tvSelectedYear)
        tvSelectedMonthInfo = findViewById(R.id.tvSelectedMonthInfo)
        progressBar = findViewById(R.id.progressBar)

        tvSelectedYear.text = selectedYear.toString()

        setupPeriodButtons()
        setupYearSwitcher()
        setupCharts()
        loadData()
    }

    private fun setupPeriodButtons() {
        val periodMap = mapOf(
            "today" to btnPeriodToday,
            "yesterday" to btnPeriodYesterday,
            "salary" to btnPeriodSalary,
            "7d" to btnPeriod7Days,
            "30d" to btnPeriod30Days,
            "month" to btnPeriodMonth,
            "year" to btnPeriodYear,
            "all" to btnPeriodAll
        )

        periodMap.forEach { (periodKey, button) ->
            button.setOnClickListener {
                if (periodKey == "salary" && getSalaryTransactions().isEmpty()) {
                    Toast.makeText(
                        this,
                        "Транзакцій із категорією «Зарплата» ще немає",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                if (selectedPeriod != periodKey || periodKey == "salary") {
                    if (periodKey != "salary") {
                        selectedSalaryTransactionId = null
                    }
                    selectedPeriod = periodKey
                    selectedCustomDateMillis = null
                    btnPeriodCustomDate.text = "Обрати дату"
                    updatePeriodButtonStyles(periodMap)
                    refreshPeriodAnalytics()
                }
            }
        }

        btnPeriodCustomDate.setOnClickListener {
            selectedSalaryTransactionId = null
            showCustomDatePicker(periodMap)
        }

        btnSalaryHistory.setOnClickListener {
            showSalaryHistoryDialog(periodMap)
        }

        updatePeriodButtonStyles(periodMap)
    }

    private fun showCustomDatePicker(periodMap: Map<String, Button>) {
        val calendar = Calendar.getInstance(kyivTz)
        if (selectedCustomDateMillis != null) {
            calendar.timeInMillis = selectedCustomDateMillis!!
        }

        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog =
            DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                val chosenCal = Calendar.getInstance(kyivTz).apply {
                    set(selectedYear, selectedMonth, selectedDay, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                selectedCustomDateMillis = chosenCal.timeInMillis
                selectedPeriod = "custom_date"

                val btnFormatter = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
                    timeZone = kyivTz
                }
                btnPeriodCustomDate.text = btnFormatter.format(chosenCal.time)
                updatePeriodButtonStyles(periodMap)
                refreshPeriodAnalytics()
            }, year, month, day)

        datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
        datePickerDialog.show()
    }

    private fun updatePeriodButtonStyles(periodMap: Map<String, Button>) {
        periodMap.forEach { (key, button) ->
            if (key == selectedPeriod) {
                button.setBackgroundResource(R.drawable.bg_glossy_green)
                button.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
            } else {
                button.setBackgroundResource(R.drawable.bg_glossy_outline)
                button.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }

        if (selectedPeriod == "custom_date") {
            btnPeriodCustomDate.setBackgroundResource(R.drawable.bg_glossy_green)
            btnPeriodCustomDate.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
        } else {
            btnPeriodCustomDate.setBackgroundResource(R.drawable.bg_glossy_outline)
            btnPeriodCustomDate.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    private fun setupYearSwitcher() {
        findViewById<TextView>(R.id.btnPrevYear).setOnClickListener {
            selectedYear--
            tvSelectedYear.text = selectedYear.toString()
            buildYearlyBarChart(allTransactions, selectedYear)
        }
        findViewById<TextView>(R.id.btnNextYear).setOnClickListener {
            selectedYear++
            tvSelectedYear.text = selectedYear.toString()
            buildYearlyBarChart(allTransactions, selectedYear)
        }
    }

    private fun setupCharts() {
        listOf(incomePieChart, expensePieChart).forEach { chart ->
            chart.description.isEnabled = false
            chart.isDrawHoleEnabled = true
            chart.holeRadius = 56f
            chart.transparentCircleRadius = 61f
            chart.setHoleColor(Color.TRANSPARENT)
            chart.setDrawCenterText(true)
            chart.setCenterTextSize(14f)
            chart.setCenterTextColor(ContextCompat.getColor(this, R.color.text_primary))
            chart.setUsePercentValues(true)
            chart.setDrawEntryLabels(false)
            chart.legend.isEnabled = false
            chart.setExtraOffsets(8f, 8f, 8f, 8f)
        }

        listOf(barChart, yearlyBarChart).forEach { chart ->
            chart.description.isEnabled = false
            chart.setDrawGridBackground(false)
            chart.setDrawBarShadow(false)
            chart.setPinchZoom(false)
            chart.isDoubleTapToZoomEnabled = false
            chart.axisRight.isEnabled = false
            chart.axisLeft.axisMinimum = 0f
            chart.axisLeft.gridColor = Color.parseColor("#E0E4E8")
            chart.axisLeft.textColor = ContextCompat.getColor(this, R.color.text_secondary)
            chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
            chart.xAxis.setDrawGridLines(false)
            chart.xAxis.granularity = 1f
            chart.xAxis.textColor = ContextCompat.getColor(this, R.color.text_secondary)
            chart.legend.textColor = ContextCompat.getColor(this, R.color.text_primary)
        }
    }

    private fun loadData() {
        val user = auth.currentUser ?: return

        db.collection("users").document(user.uid).collection("transactions")
            .orderBy("date", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                progressBar.visibility = View.GONE
                allTransactions = snapshot.toObjects(Transaction::class.java)

                if (allTransactions.isEmpty()) {
                    Toast.makeText(this, "Немає даних для статистики", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                refreshPeriodAnalytics()
                buildYearlyBarChart(allTransactions, selectedYear)
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Помилка завантаження даних", Toast.LENGTH_SHORT).show()
            }
    }

    private fun getFilteredTransactionsForPeriod(): PeriodReportData {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance(kyivTz)

        return when (selectedPeriod) {
            "today" -> {
                tvReportPeriodTitle.text = "Звіт за сьогодні"
                val todayYear = cal.get(Calendar.YEAR)
                val todayDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
                val endOfToday = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val filtered = allTransactions.filter {
                    cal.timeInMillis = it.date
                    cal.get(Calendar.YEAR) == todayYear && cal.get(Calendar.DAY_OF_YEAR) == todayDayOfYear
                }
                PeriodReportData(filtered, 1, endOfToday)
            }

            "yesterday" -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale("uk", "UA")).apply {
                    timeZone = kyivTz
                }.format(cal.time)
                tvReportPeriodTitle.text = "Звіт за $dateStr"

                val yesterdayYear = cal.get(Calendar.YEAR)
                val yesterdayDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
                val endOfYesterday = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val filtered = allTransactions.filter {
                    cal.timeInMillis = it.date
                    cal.get(Calendar.YEAR) == yesterdayYear && cal.get(Calendar.DAY_OF_YEAR) == yesterdayDayOfYear
                }
                PeriodReportData(filtered, 1, endOfYesterday)
            }

            "custom_date" -> {
                val targetMillis = selectedCustomDateMillis ?: now
                cal.timeInMillis = targetMillis
                val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale("uk", "UA")).apply {
                    timeZone = kyivTz
                }.format(cal.time)
                tvReportPeriodTitle.text = "Звіт за $dateStr"

                val startOfDay = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val endOfDay = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val filtered = allTransactions.filter { it.date in startOfDay..endOfDay }
                PeriodReportData(filtered, 1, endOfDay)
            }

            "salary" -> {
                val salaryList = getSalaryTransactions()
                val targetSalary = salaryList.find { it.id == selectedSalaryTransactionId }
                    ?: salaryList.firstOrNull()

                if (targetSalary == null) {
                    tvReportPeriodTitle.text = "З останньої ЗП"
                    PeriodReportData(emptyList(), 1, now)
                } else {
                    val nextSalary = salaryList
                        .filter { it.date > targetSalary.date }
                        .minByOrNull { it.date }
                    val endMillis = nextSalary?.let { it.date - 1L } ?: now

                    val shortDateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
                        timeZone = kyivTz
                    }
                    val startLabel = shortDateFmt.format(Date(targetSalary.date))
                    tvReportPeriodTitle.text = if (nextSalary == null) {
                        "Із ЗП від $startLabel"
                    } else {
                        "Цикл ЗП: $startLabel – ${shortDateFmt.format(Date(endMillis))}"
                    }

                    val filtered =
                        allTransactions.filter { it.date in targetSalary.date..endMillis }
                    val daysSpan = max(
                        1,
                        ((endMillis - targetSalary.date) / (24L * 60 * 60 * 1000)).toInt() + 1
                    )
                    PeriodReportData(filtered, daysSpan, endMillis)
                }
            }

            "7d" -> {
                tvReportPeriodTitle.text = "Звіт за останні 7 днів"
                val start = now - 7L * 24 * 60 * 60 * 1000
                PeriodReportData(allTransactions.filter { it.date >= start }, 7, now)
            }

            "30d" -> {
                tvReportPeriodTitle.text = "Звіт за останні 30 днів"
                val start = now - 30L * 24 * 60 * 60 * 1000
                PeriodReportData(allTransactions.filter { it.date >= start }, 30, now)
            }

            "month" -> {
                val monthName = SimpleDateFormat("LLLL yyyy", Locale("uk", "UA")).apply {
                    timeZone = kyivTz
                }.format(Date(now)).replaceFirstChar { it.uppercase() }
                tvReportPeriodTitle.text = "Звіт за $monthName"

                val currentMonth = cal.get(Calendar.MONTH)
                val currentYear = cal.get(Calendar.YEAR)
                val daysPassed = max(1, cal.get(Calendar.DAY_OF_MONTH))
                val endOfMonth = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val filtered = allTransactions.filter {
                    cal.timeInMillis = it.date
                    cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth
                }
                PeriodReportData(filtered, daysPassed, endOfMonth)
            }

            "year" -> {
                val currentYear = cal.get(Calendar.YEAR)
                tvReportPeriodTitle.text = "Звіт за $currentYear рік"
                val daysPassed = max(1, cal.get(Calendar.DAY_OF_YEAR))
                val endOfYear = (cal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis

                val filtered = allTransactions.filter {
                    cal.timeInMillis = it.date
                    cal.get(Calendar.YEAR) == currentYear
                }
                PeriodReportData(filtered, daysPassed, endOfYear)
            }

            else -> {
                tvReportPeriodTitle.text = "Звіт за весь період"
                val minDate = allTransactions.minOfOrNull { it.date } ?: now
                val maxDate = allTransactions.maxOfOrNull { it.date } ?: now
                val daysSpan = max(1, ((now - minDate) / (24L * 60 * 60 * 1000)).toInt() + 1)
                PeriodReportData(allTransactions, daysSpan, max(now, maxDate))
            }
        }
    }

    private fun refreshPeriodAnalytics() {
        val reportData = getFilteredTransactionsForPeriod()
        val filtered = reportData.transactions
        val daysCount = reportData.daysCount

        recordedBalance = allTransactions
            .filter { it.date <= reportData.periodEndMillis }
            .sumOf { if (it.type == "income") it.amount else -it.amount }
        updateRecordedBalanceUI()

        val totalIncome = filtered.filter { it.type == "income" }.sumOf { it.amount }
        val totalExpense = filtered.filter { it.type == "expense" }.sumOf { it.amount }
        val netResult = totalIncome - totalExpense
        val avgDailyExpense = if (daysCount > 0) totalExpense / daysCount else 0.0

        tvReportIncome.text = String.format(Locale.US, "+ %.2f ₴", totalIncome)
        tvReportExpense.text = String.format(Locale.US, "- %.2f ₴", totalExpense)

        if (netResult >= 0) {
            tvReportNet.text = String.format(Locale.US, "+ %.2f ₴", netResult)
            tvReportNet.setTextColor(ContextCompat.getColor(this, R.color.dark_green))
        } else {
            tvReportNet.text = String.format(Locale.US, "- %.2f ₴", abs(netResult))
            tvReportNet.setTextColor(ContextCompat.getColor(this, R.color.dark_red))
        }

        tvReportAvgDaily.text = String.format(Locale.US, "%.2f ₴", avgDailyExpense)

        updateSalaryCycleCard()
        buildSmartInsight(filtered, totalIncome, totalExpense, netResult)
        buildPieSection(
            transactions = filtered,
            type = "expense",
            chart = expensePieChart,
            cardView = cardExpensePie,
            breakdownContainer = layoutExpenseBreakdown,
            palette = expensePalette,
            centerLabel = "Витрати"
        )
        buildPieSection(
            transactions = filtered,
            type = "income",
            chart = incomePieChart,
            cardView = cardIncomePie,
            breakdownContainer = layoutIncomeBreakdown,
            palette = incomePalette,
            centerLabel = "Доходи"
        )
        buildDailyBarChart(filtered)
    }

    private fun updateRecordedBalanceUI() {
        tvReportBalance.text = if (isRecordedBalanceVisible) {
            String.format(Locale.US, "%.2f ₴", recordedBalance)
        } else {
            "••••• ₴"
        }
    }

    private fun buildSmartInsight(
        transactions: List<Transaction>,
        totalIncome: Double,
        totalExpense: Double,
        netResult: Double
    ) {
        if (transactions.isEmpty()) {
            cardTrend.visibility = View.GONE
            return
        }

        cardTrend.visibility = View.VISIBLE
        val topExpense = transactions.filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { it.value.sumOf { t -> t.amount } }
            .maxByOrNull { it.value }

        val topCatSuffix = if (topExpense != null && totalExpense > 0) {
            val share = (topExpense.value / totalExpense) * 100
            String.format(Locale.US, "\nНайбільша витрата: %s (%.0f%%).", topExpense.key, share)
        } else {
            ""
        }

        val periodSalaries = transactions.filter {
            it.type == "income" && it.category.equals("Зарплата", ignoreCase = true)
        }
        val allSalaries = allTransactions.filter {
            it.type == "income" && it.category.equals("Зарплата", ignoreCase = true)
        }

        val maxSalary = (periodSalaries.ifEmpty { allSalaries })
            .sortedByDescending { it.date }
            .maxByOrNull { it.amount }

        val topSalarySuffix = if (maxSalary != null) {
            val dateFormatter = SimpleDateFormat("dd.MM.yyyy", Locale("uk", "UA")).apply {
                timeZone = kyivTz
            }
            val dateStr = dateFormatter.format(Date(maxSalary.date))
            val label = if (periodSalaries.isNotEmpty()) {
                "Найбільша ЗП"
            } else {
                "Найбільша ЗП (за весь час)"
            }
            String.format(Locale.US, "\n%s: +%.2f ₴ (%s).", label, maxSalary.amount, dateStr)
        } else {
            ""
        }

        if (netResult >= 0) {
            val savingsRate =
                if (totalIncome > 0) ((netResult / totalIncome) * 100).toInt() else 100
            ivTrendArrow.setImageResource(R.drawable.ic_arrow_up_flat)
            ivTrendArrow.setColorFilter(ContextCompat.getColor(this, R.color.dark_green))
            tvTrendText.text = String.format(
                Locale.US,
                "Профіцит +%.2f ₴ (збережено %d%% доходу).%s%s",
                netResult,
                savingsRate,
                topCatSuffix,
                topSalarySuffix
            )
        } else {
            ivTrendArrow.setImageResource(R.drawable.ic_arrow_down_flat)
            ivTrendArrow.setColorFilter(ContextCompat.getColor(this, R.color.dark_red))
            tvTrendText.text = String.format(
                Locale.US,
                "Витрати перевищують доходи на %.2f ₴.%s%s",
                abs(netResult),
                topCatSuffix,
                topSalarySuffix
            )
        }
    }

    private fun buildPieSection(
        transactions: List<Transaction>,
        type: String,
        chart: PieChart,
        cardView: CardView,
        breakdownContainer: LinearLayout,
        palette: List<Int>,
        centerLabel: String
    ) {
        val sortedCategories = transactions.filter { it.type == type }
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .filter { it.value > 0 }
            .toList()
            .sortedByDescending { it.second }

        if (sortedCategories.isEmpty()) {
            cardView.visibility = View.GONE
            return
        }

        cardView.visibility = View.VISIBLE
        val totalSum = sortedCategories.sumOf { it.second }

        val entries = ArrayList<PieEntry>()
        val sliceColors = ArrayList<Int>()

        sortedCategories.forEachIndexed { index, (category, amount) ->
            entries.add(PieEntry(amount.toFloat(), category))
            sliceColors.add(palette[index % palette.size])
        }

        val dataSet = PieDataSet(entries, "").apply {
            colors = sliceColors
            sliceSpace = 2.5f
            selectionShift = 6f
            yValuePosition = PieDataSet.ValuePosition.INSIDE_SLICE
        }

        val data = PieData(dataSet).apply {
            setValueTextSize(11f)
            setValueTextColor(Color.WHITE)
            setValueFormatter(object : ValueFormatter() {
                override fun getPieLabel(value: Float, pieEntry: PieEntry?): String {
                    return if (value >= 6f) String.format(Locale.US, "%.0f%%", value) else ""
                }
            })
        }

        chart.centerText = String.format(Locale.US, "%s\n%.2f ₴", centerLabel, totalSum)
        chart.data = data
        chart.highlightValues(null)
        chart.invalidate()
        chart.animateY(700)

        breakdownContainer.removeAllViews()
        val density = resources.displayMetrics.density

        sortedCategories.forEachIndexed { index, (category, amount) ->
            val color = sliceColors[index]
            val percent = if (totalSum > 0) (amount / totalSum) * 100 else 0.0

            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
                setOnClickListener {
                    chart.highlightValue(index.toFloat(), 0, false)
                }
            }

            val topLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val dot = View(this).apply {
                layoutParams =
                    LinearLayout.LayoutParams((12 * density).toInt(), (12 * density).toInt())
                        .apply {
                            marginEnd = (10 * density).toInt()
                        }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }

            val tvCatName = TextView(this).apply {
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = category
                textSize = 15f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }

            val tvPercent = TextView(this).apply {
                text = String.format(Locale.US, "%.1f%%", percent)
                textSize = 13f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
                setPadding(0, 0, (10 * density).toInt(), 0)
            }

            val tvCatAmount = TextView(this).apply {
                text = String.format(Locale.US, "%.2f ₴", amount)
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }

            topLine.addView(dot)
            topLine.addView(tvCatName)
            topLine.addView(tvPercent)
            topLine.addView(tvCatAmount)

            val progressBg = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (5 * density).toInt()
                ).apply {
                    topMargin = (6 * density).toInt()
                }
                background = GradientDrawable().apply {
                    cornerRadius = 8 * density
                    setColor(Color.parseColor("#E0E4E8"))
                }
            }

            val progressFill = View(this).apply {
                val fraction = (percent / 100.0).toFloat().coerceIn(0.02f, 1f)
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, fraction)
                background = GradientDrawable().apply {
                    cornerRadius = 8 * density
                    setColor(color)
                }
            }

            val progressEmpty = View(this).apply {
                val remainder = (1f - (percent / 100.0).toFloat()).coerceAtLeast(0f)
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, remainder)
            }

            progressBg.addView(progressFill)
            progressBg.addView(progressEmpty)

            rowLayout.addView(topLine)
            rowLayout.addView(progressBg)
            breakdownContainer.addView(rowLayout)
        }
    }

    private fun buildDailyBarChart(transactions: List<Transaction>) {
        if (transactions.isEmpty()) {
            barChart.clear()
            tvSelectedDayInfo.text = "Немає операцій за обраний період"
            return
        }

        val dayKeyFormat =
            SimpleDateFormat("yyyyMMdd", Locale.getDefault()).apply { timeZone = kyivTz }
        val dayLabelFormat =
            SimpleDateFormat("dd.MM", Locale.getDefault()).apply { timeZone = kyivTz }

        val groupedByDay = transactions.groupBy { dayKeyFormat.format(Date(it.date)) }.toSortedMap()

        val incomeEntries = ArrayList<BarEntry>()
        val expenseEntries = ArrayList<BarEntry>()
        val xAxisLabels = ArrayList<String>()
        val dayStatsList = ArrayList<Triple<String, Float, Float>>()

        var index = 0f
        for ((_, dayTransactions) in groupedByDay) {
            val label = dayLabelFormat.format(Date(dayTransactions.first().date))
            val dIncome =
                dayTransactions.filter { it.type == "income" }.sumOf { it.amount }.toFloat()
            val dExpense =
                dayTransactions.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()

            xAxisLabels.add(label)
            dayStatsList.add(Triple(label, dIncome, dExpense))
            incomeEntries.add(BarEntry(index, dIncome))
            expenseEntries.add(BarEntry(index, dExpense))
            index++
        }

        val incomeDataSet = BarDataSet(incomeEntries, "Дохід").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green)
            setDrawValues(false)
        }
        val expenseDataSet = BarDataSet(expenseEntries, "Витрата").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red)
            setDrawValues(false)
        }

        val barWidth = 0.32f
        val barSpace = 0.04f
        val groupSpace = 0.28f

        val data = BarData(incomeDataSet, expenseDataSet).apply {
            this.barWidth = barWidth
        }

        barChart.data = data
        barChart.xAxis.valueFormatter = IndexAxisValueFormatter(xAxisLabels)
        barChart.xAxis.setCenterAxisLabels(true)
        barChart.xAxis.axisMinimum = 0f
        barChart.xAxis.axisMaximum = xAxisLabels.size.toFloat()

        barChart.groupBars(0f, groupSpace, barSpace)
        barChart.setVisibleXRangeMaximum(7f)
        barChart.moveViewToX(max(0f, xAxisLabels.size - 7f))

        tvSelectedDayInfo.text = "Натисніть на стовпчик для деталей"
        barChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val idx = e?.x?.toInt() ?: return
                if (idx in dayStatsList.indices) {
                    val (dateLbl, inc, exp) = dayStatsList[idx]
                    tvSelectedDayInfo.text = String.format(
                        Locale.US,
                        "%s:  Дохід +%.2f ₴  |  Витрата -%.2f ₴",
                        dateLbl,
                        inc,
                        exp
                    )
                }
            }

            override fun onNothingSelected() {
                tvSelectedDayInfo.text = "Натисніть на стовпчик для деталей"
            }
        })

        barChart.invalidate()
        barChart.animateY(600)
    }

    private fun buildYearlyBarChart(transactions: List<Transaction>, year: Int) {
        val cal = Calendar.getInstance(kyivTz)
        val yearlyTransactions = transactions.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) == year
        }

        val monthNames = arrayOf(
            "Січ", "Лют", "Бер", "Кві", "Тра", "Чер",
            "Лип", "Сер", "Вер", "Жов", "Лис", "Гру"
        )
        val incomeEntries = ArrayList<BarEntry>()
        val expenseEntries = ArrayList<BarEntry>()
        val monthlyTotals = ArrayList<Pair<Float, Float>>()

        for (month in 0..11) {
            val monthTransactions = yearlyTransactions.filter {
                cal.timeInMillis = it.date
                cal.get(Calendar.MONTH) == month
            }
            val mIncome =
                monthTransactions.filter { it.type == "income" }.sumOf { it.amount }.toFloat()
            val mExpense =
                monthTransactions.filter { it.type == "expense" }.sumOf { it.amount }.toFloat()

            monthlyTotals.add(mIncome to mExpense)
            incomeEntries.add(BarEntry(month.toFloat(), mIncome))
            expenseEntries.add(BarEntry(month.toFloat(), mExpense))
        }

        val incomeDataSet = BarDataSet(incomeEntries, "Дохід").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green)
            setDrawValues(false)
        }
        val expenseDataSet = BarDataSet(expenseEntries, "Витрата").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red)
            setDrawValues(false)
        }

        val barWidth = 0.32f
        val barSpace = 0.04f
        val groupSpace = 0.28f

        val data = BarData(incomeDataSet, expenseDataSet).apply {
            this.barWidth = barWidth
        }

        yearlyBarChart.data = data
        yearlyBarChart.xAxis.valueFormatter = IndexAxisValueFormatter(monthNames)
        yearlyBarChart.xAxis.setCenterAxisLabels(true)
        yearlyBarChart.xAxis.labelCount = 12
        yearlyBarChart.xAxis.axisMinimum = 0f
        yearlyBarChart.xAxis.axisMaximum = 12f

        yearlyBarChart.groupBars(0f, groupSpace, barSpace)
        tvSelectedMonthInfo.text = "Натисніть на місяць для перегляду сум"

        yearlyBarChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val monthIdx = e?.x?.toInt() ?: return
                if (monthIdx in 0..11) {
                    val (mInc, mExp) = monthlyTotals[monthIdx]
                    tvSelectedMonthInfo.text = String.format(
                        Locale.US,
                        "%s %d:  Дохід +%.2f ₴  |  Витрата -%.2f ₴",
                        monthNames[monthIdx],
                        year,
                        mInc,
                        mExp
                    )
                }
            }

            override fun onNothingSelected() {
                tvSelectedMonthInfo.text = "Натисніть на місяць для перегляду сум"
            }
        })

        yearlyBarChart.invalidate()
        yearlyBarChart.animateY(700)
    }

    private fun getSalaryTransactions(): List<Transaction> {
        return allTransactions
            .filter {
                it.type == "income" && it.category.trim().equals("Зарплата", ignoreCase = true)
            }
            .sortedByDescending { it.date }
    }

    private fun updateSalaryCycleCard() {
        val salaryList = getSalaryTransactions()
        if (salaryList.isEmpty()) {
            cardSalaryCycle.visibility = View.GONE
            return
        }

        val targetSalary =
            salaryList.find { it.id == selectedSalaryTransactionId } ?: salaryList.first()
        val nextSalary = salaryList
            .filter { it.date > targetSalary.date }
            .minByOrNull { it.date }

        val now = System.currentTimeMillis()
        val endMillis = nextSalary?.let { it.date - 1L } ?: now
        val cycleTransactions = allTransactions.filter { it.date in targetSalary.date..endMillis }

        val salaryReceived = cycleTransactions
            .filter {
                it.type == "income" && it.category.trim().equals("Зарплата", ignoreCase = true)
            }
            .sumOf { it.amount }
        val otherIncome = cycleTransactions
            .filter {
                it.type == "income" && !it.category.trim().equals("Зарплата", ignoreCase = true)
            }
            .sumOf { it.amount }
        val totalCycleIncome = salaryReceived + otherIncome
        val spentSinceSalary = cycleTransactions
            .filter { it.type == "expense" }
            .sumOf { it.amount }

        val daysElapsed =
            max(1, ((endMillis - targetSalary.date) / (24L * 60 * 60 * 1000)).toInt() + 1)
        val dateTimeFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply {
            timeZone = kyivTz
        }
        val shortDateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
            timeZone = kyivTz
        }

        cardSalaryCycle.visibility = View.VISIBLE
        btnSalaryHistory.text = if (salaryList.size > 1) {
            "Історія (${salaryList.size})"
        } else {
            "Деталі"
        }

        tvSalaryCycleSubtitle.text = if (nextSalary == null) {
            "Отримано ${dateTimeFmt.format(Date(targetSalary.date))} • минуло $daysElapsed дн."
        } else {
            "Період ${shortDateFmt.format(Date(targetSalary.date))} – ${
                shortDateFmt.format(
                    Date(
                        endMillis
                    )
                )
            } ($daysElapsed дн.)"
        }

        tvSalaryReceivedAmount.text = if (otherIncome > 0.0) {
            String.format(Locale.US, "+ %.2f ₴ (+%.0f інше)", salaryReceived, otherIncome)
        } else {
            String.format(Locale.US, "+ %.2f ₴", salaryReceived)
        }
        tvSalarySpentAmount.text = String.format(Locale.US, "- %.2f ₴", spentSinceSalary)

        val diff = totalCycleIncome - spentSinceSalary
        val spentPercentOfSalary =
            if (salaryReceived > 0.0) (spentSinceSalary / salaryReceived) * 100.0 else 0.0

        if (diff >= 0.0) {
            tvSalaryDiffStatus.text = String.format(
                Locale.US,
                "Отримано більше на +%.2f ₴ (витрачено %.1f%% від ЗП)",
                diff,
                spentPercentOfSalary
            )
            tvSalaryDiffStatus.setTextColor(ContextCompat.getColor(this, R.color.dark_green))
        } else {
            tvSalaryDiffStatus.text = String.format(
                Locale.US,
                "Витрачено більше на -%.2f ₴ (%.1f%% від ЗП)",
                abs(diff),
                spentPercentOfSalary
            )
            tvSalaryDiffStatus.setTextColor(ContextCompat.getColor(this, R.color.dark_red))
        }

        val barColor = when {
            spentPercentOfSalary > 100.0 -> ContextCompat.getColor(this, R.color.dark_red)
            spentPercentOfSalary >= 80.0 -> Color.parseColor("#EF6C00")
            else -> ContextCompat.getColor(this, R.color.dark_green)
        }

        val density = resources.displayMetrics.density
        val fillFraction = (spentPercentOfSalary / 100.0).toFloat().coerceIn(0.02f, 1f)
        val emptyFraction = (1f - fillFraction).coerceAtLeast(0f)

        viewSalaryProgressFill.layoutParams =
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, fillFraction)
        viewSalaryProgressFill.background = GradientDrawable().apply {
            cornerRadius = 8 * density
            setColor(barColor)
        }

        (viewSalaryProgressFill.parent as? View)?.apply {
            clipToOutline = true;
            background = GradientDrawable().apply {
                cornerRadius = 8 * resources.displayMetrics.density;
                setColor(ContextCompat.getColor(this@StatisticsActivity, R.color.divider_color))
            }
        }

        viewSalaryProgressEmpty.layoutParams =
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, emptyFraction)
    }

    private fun showSalaryHistoryDialog(periodMap: Map<String, Button>) {
        val salaryList = getSalaryTransactions()
        if (salaryList.isEmpty()) return

        val density = resources.displayMetrics.density
        val shortDateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
            timeZone = kyivTz
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            timeZone = kyivTz
        }
        val now = System.currentTimeMillis()
        val activeSalaryId = selectedSalaryTransactionId ?: salaryList.first().id
        val avgSalary = salaryList.sumOf { it.amount } / salaryList.size

        val rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (16 * density).toInt(),
                (12 * density).toInt(),
                (16 * density).toInt(),
                (4 * density).toInt()
            )
        }

        val summaryStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                (12 * density).toInt(),
                (8 * density).toInt(),
                (12 * density).toInt(),
                (8 * density).toInt()
            )
            background = GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(
                    androidx.core.graphics.ColorUtils.setAlphaComponent(
                        ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green),
                        24
                    )
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (10 * density).toInt()
            }
        }

        val tvTotalCycles = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = "Виплат: ${salaryList.size}"
            textSize = 13f
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
        }

        val tvAvgSalary = TextView(this).apply {
            text = String.format(Locale.US, "Середня ЗП: %.2f ₴", avgSalary)
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
        }

        summaryStrip.addView(tvTotalCycles)
        summaryStrip.addView(tvAvgSalary)
        rootContainer.addView(summaryStrip)

        val scrollHeight = if (salaryList.size > 3) {
            (430 * density).toInt()
        } else {
            LinearLayout.LayoutParams.WRAP_CONTENT
        }

        val scrollView = android.widget.ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                scrollHeight
            )
            isVerticalScrollBarEnabled = false
        }

        val cardsList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(cardsList)
        rootContainer.addView(scrollView)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Усі зарплатні цикли")
            .setView(rootContainer)
            .setNegativeButton("Закрити", null)
            .create()

        salaryList.forEachIndexed { index, salaryTx ->
            val nextSalary = if (index > 0) salaryList[index - 1] else null
            val endMillis = nextSalary?.let { it.date - 1L } ?: now
            val cycleTx = allTransactions.filter { it.date in salaryTx.date..endMillis }

            val salaryReceived = salaryTx.amount
            val otherIncome = cycleTx
                .filter { it.type == "income" && it.id != salaryTx.id }
                .sumOf { it.amount }
            val totalCycleIncome = salaryReceived + otherIncome
            val expenseSum = cycleTx.filter { it.type == "expense" }.sumOf { it.amount }
            val diff = totalCycleIncome - expenseSum
            val spentPercent =
                if (salaryReceived > 0.0) (expenseSum / salaryReceived) * 100.0 else 0.0
            val daysElapsed =
                max(1, ((endMillis - salaryTx.date) / (24L * 60 * 60 * 1000)).toInt() + 1)

            val startLabel = shortDateFmt.format(Date(salaryTx.date))
            val endLabel =
                if (nextSalary == null) "сьогодні" else shortDateFmt.format(Date(endMillis))
            val isSelectedCard = salaryTx.id == activeSalaryId

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(
                    if (isSelectedCard) R.drawable.bg_glossy_card_selected else R.drawable.bg_glossy_card
                )
                setPadding(
                    (14 * density).toInt(),
                    (12 * density).toInt(),
                    (14 * density).toInt(),
                    (12 * density).toInt()
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index < salaryList.lastIndex) {
                        bottomMargin = (10 * density).toInt()
                    }
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedSalaryTransactionId = salaryTx.id
                    selectedPeriod = "salary"
                    selectedCustomDateMillis = null
                    btnPeriodCustomDate.text = "Обрати дату"
                    updatePeriodButtonStyles(periodMap)
                    refreshPeriodAnalytics()
                    dialog.dismiss()
                }
            }

            val headerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val titleCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvDates = TextView(this).apply {
                text = "$startLabel  →  $endLabel"
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }

            val commentPart = if (salaryTx.comment.isNotBlank()) " • ${salaryTx.comment}" else ""
            val tvMeta = TextView(this).apply {
                text =
                    "Отримано о ${timeFmt.format(Date(salaryTx.date))} • $daysElapsed дн.$commentPart"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
                setPadding(0, (2 * density).toInt(), 0, 0)
            }

            titleCol.addView(tvDates)
            titleCol.addView(tvMeta)
            headerRow.addView(titleCol)

            val badgeText = when {
                nextSalary == null -> "Поточний"
                isSelectedCard -> "Обрано"
                else -> null
            }

            if (badgeText != null) {
                val badge = TextView(this).apply {
                    text = badgeText
                    textSize = 11f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            this@StatisticsActivity,
                            R.color.dark_green
                        )
                    )
                    setPadding(
                        (10 * density).toInt(),
                        (4 * density).toInt(),
                        (10 * density).toInt(),
                        (4 * density).toInt()
                    )
                    background = GradientDrawable().apply {
                        cornerRadius = 50f * density
                        setColor(
                            androidx.core.graphics.ColorUtils.setAlphaComponent(
                                ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green),
                                32
                            )
                        )
                    }
                }
                headerRow.addView(badge)
            }

            card.addView(headerRow)

            val divider = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (1 * density).toInt().coerceAtLeast(1)
                ).apply {
                    topMargin = (10 * density).toInt()
                    bottomMargin = (10 * density).toInt()
                }
                setBackgroundColor(Color.parseColor("#26808080"))
            }
            card.addView(divider)

            val amountsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val incomeCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvSalaryLbl = TextView(this).apply {
                text = "Зарплата"
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            }

            val tvSalaryVal = TextView(this).apply {
                text = String.format(Locale.US, "+ %.2f ₴", salaryReceived)
                textSize = 15.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
                setPadding(0, (2 * density).toInt(), 0, 0)
            }

            incomeCol.addView(tvSalaryLbl)
            incomeCol.addView(tvSalaryVal)

            if (otherIncome > 0.0) {
                val tvOtherInc = TextView(this).apply {
                    text = String.format(Locale.US, "+%.2f ₴ інше", otherIncome)
                    textSize = 11.5f
                    setTextColor(
                        ContextCompat.getColor(
                            this@StatisticsActivity,
                            R.color.text_secondary
                        )
                    )
                }
                incomeCol.addView(tvOtherInc)
            }

            val expenseCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvExpenseLbl = TextView(this).apply {
                text = "Витрачено"
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            }

            val tvExpenseVal = TextView(this).apply {
                text = String.format(Locale.US, "- %.2f ₴", expenseSum)
                textSize = 15.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red))
                setPadding(0, (2 * density).toInt(), 0, 0)
            }

            expenseCol.addView(tvExpenseLbl)
            expenseCol.addView(tvExpenseVal)

            amountsRow.addView(incomeCol)
            amountsRow.addView(expenseCol)
            card.addView(amountsRow)

            val barColor = when {
                spentPercent > 100.0 -> ContextCompat.getColor(this, R.color.dark_red)
                spentPercent >= 80.0 -> Color.parseColor("#EF6C00")
                else -> ContextCompat.getColor(this, R.color.dark_green)
            }

            val progressTrack = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (5 * density).toInt()
                ).apply {
                    topMargin = (10 * density).toInt()
                }
                background = GradientDrawable().apply {
                    cornerRadius = 8f * density
                    setColor(Color.parseColor("#26808080"))
                }
            }

            val fillFraction = (spentPercent / 100.0).toFloat().coerceIn(0.02f, 1f)
            val emptyFraction = (1f - fillFraction).coerceAtLeast(0f)

            val fillView = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    fillFraction
                )
                background = GradientDrawable().apply {
                    cornerRadius = 8f * density
                    setColor(barColor)
                }
            }

            val emptyView = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    emptyFraction
                )
            }

            progressTrack.addView(fillView)
            progressTrack.addView(emptyView)
            card.addView(progressTrack)

            val footerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (8 * density).toInt(), 0, 0)
            }

            val tvFooterLabel = TextView(this).apply {
                layoutParams =
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = "Підсумок циклу"
                textSize = 12f
                setTextColor(
                    ContextCompat.getColor(
                        this@StatisticsActivity,
                        R.color.text_secondary
                    )
                )
            }

            val sign = if (diff >= 0.0) "+" else "-"
            val tvFooterValue = TextView(this).apply {
                text = String.format(
                    Locale.US,
                    "%s %.2f ₴ (%.1f%%)",
                    sign,
                    abs(diff),
                    spentPercent
                )
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        this@StatisticsActivity,
                        if (diff >= 0.0) R.color.dark_green else R.color.dark_red
                    )
                )
            }

            footerRow.addView(tvFooterLabel)
            footerRow.addView(tvFooterValue)
            card.addView(footerRow)

            cardsList.addView(card)
        }

        dialog.show()
    }
}