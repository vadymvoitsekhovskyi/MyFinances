package com.project.course.myfinance

import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.CombinedChart
import com.github.mikephil.charting.charts.HorizontalBarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.CombinedData
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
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
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max

class StatisticsActivity : BaseNetworkActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val kyivTz = TimeZone.getTimeZone("Europe/Kyiv")
    private val kyivZone = StatisticsAnalyticsHelper.kyivZone
    private val ukLocale = StatisticsAnalyticsHelper.ukLocale

    private var allTransactions: List<Transaction> = emptyList()
    private var currentFiltered: List<Transaction> = emptyList()
    private var openingBalanceTx: Transaction? = null

    private var selectedPeriod = "today"
    private var selectedYear = Calendar.getInstance(kyivTz).get(Calendar.YEAR)
    private var selectedCustomDateMillis: Long? = null
    private var selectedSalaryTransactionId: String? = null
    private var isRecordedBalanceVisible = false
    private var recordedBalance = 0.0

    // Нові стани з MyFinances-v2.html
    private var salaryCycleSalaryOnly = true
    private var heroSalaryDirectMode = true
    private var isReconcileExpanded = false
    private var cashflowGranularity = CashflowGranularity.MONTH
    private var merchantMode = true
    private var hasUserEditedKeyword = false
    private var lastSelectedCashflowBucket: CashflowBucket? = null

    // Періоди
    private lateinit var btnPeriodToday: Button
    private lateinit var btnPeriodYesterday: Button
    private lateinit var btnPeriodSalary: Button
    private lateinit var btnPeriodSinceFirstSalary: Button
    private lateinit var btnPeriodCustomDate: Button
    private lateinit var btnPeriod7Days: Button
    private lateinit var btnPeriod30Days: Button
    private lateinit var btnPeriodMonth: Button
    private lateinit var btnPeriodYear: Button
    private lateinit var btnPeriodAll: Button

    // Зведений звіт
    private lateinit var tvReportPeriodTitle: TextView
    private lateinit var btnOpenPeriodJournal: TextView
    private lateinit var tvReportBalance: TextView
    private lateinit var tvReportOpeningNote: TextView
    private lateinit var tvReportIncome: TextView
    private lateinit var tvReportIncomeMeta: TextView
    private lateinit var tvReportExpense: TextView
    private lateinit var tvReportExpenseMeta: TextView
    private lateinit var tvReportExpenseShare: TextView
    private lateinit var tvReportNet: TextView
    private lateinit var tvReportAvgDaily: TextView
    private lateinit var tvReportSavingsRate: TextView

    // Зарплатний цикл
    private lateinit var cardSalaryCycle: CardView
    private lateinit var btnSalaryHistory: TextView
    private lateinit var tvSalaryCycleSubtitle: TextView
    private lateinit var btnSalaryBasisOnly: Button
    private lateinit var btnSalaryBasisAll: Button
    private lateinit var tvSalaryReceivedAmount: TextView
    private lateinit var tvSalarySpentAmount: TextView
    private lateinit var tvSalaryStatusBadge: TextView
    private lateinit var viewSalaryProgressFill: View
    private lateinit var viewSalaryProgressEmpty: View
    private lateinit var tvSalaryDiffStatus: TextView
    private lateinit var tvSalaryMetaExtra: TextView

    // Глобальна картка ЗП + звірка
    private lateinit var cardGlobalSalary: CardView
    private lateinit var btnHeroModeDirect: Button
    private lateinit var btnHeroModeNetOther: Button
    private lateinit var tvHeroSalarySubtitle: TextView
    private lateinit var tvHeroSalaryTotal: TextView
    private lateinit var tvHeroSalaryMeta: TextView
    private lateinit var tvHeroSalarySpentTitle: TextView
    private lateinit var tvHeroSalarySpent: TextView
    private lateinit var tvHeroSalaryRemaining: TextView
    private lateinit var viewHeroProgressFill: View
    private lateinit var viewHeroProgressEmpty: View
    private lateinit var tvHeroSalaryModeNote: TextView
    private lateinit var btnToggleReconcile: TextView
    private lateinit var layoutReconcileDetails: LinearLayout
    private lateinit var tvReconcileContent: TextView

    // Тренд + інсайти
    private lateinit var cardTrend: CardView
    private lateinit var ivTrendArrow: ImageView
    private lateinit var tvTrendText: TextView
    private lateinit var layoutSmartInsights: LinearLayout

    // Кругові діаграми
    private lateinit var cardIncomePie: CardView
    private lateinit var cardExpensePie: CardView
    private lateinit var incomePieChart: PieChart
    private lateinit var expensePieChart: PieChart
    private lateinit var layoutIncomeBreakdown: LinearLayout
    private lateinit var layoutExpenseBreakdown: LinearLayout

    // Динаміка (CombinedChart)
    private lateinit var btnCashflowDay: Button
    private lateinit var btnCashflowWeek: Button
    private lateinit var btnCashflowMonth: Button
    private lateinit var cashflowChart: CombinedChart
    private lateinit var tvSelectedDayInfo: TextView

    // Заклади / ключові слова
    private lateinit var btnModeMerchants: Button
    private lateinit var btnModeKeywords: Button
    private lateinit var tvMerchantChartTitle: TextView
    private lateinit var topMerchantsChart: HorizontalBarChart
    private lateinit var etKeywordLookup: EditText
    private lateinit var layoutQuickKeywordChips: LinearLayout
    private lateinit var layoutKeywordResult: LinearLayout
    private lateinit var layoutMerchantList: LinearLayout

    // Часові патерни
    private lateinit var weekdayChart: BarChart
    private lateinit var tvSelectedWeekdayInfo: TextView
    private lateinit var hourlyChart: LineChart
    private lateinit var tvSelectedHourInfo: TextView

    // Річний графік
    private lateinit var yearlyBarChart: BarChart
    private lateinit var tvSelectedYear: TextView
    private lateinit var tvSelectedMonthInfo: TextView
    private lateinit var tvYearlyNote: TextView
    private lateinit var progressBar: ProgressBar

    private var currentUsdRate: Double = 0.0
    private var currentEurRate: Double = 0.0

    private data class PeriodReportData(
        val transactions: List<Transaction>,
        val daysCount: Int,
        val periodEndMillis: Long
    )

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

    override fun onNetworkRestored() {
        if (allTransactions.isEmpty()) loadData()
    }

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

        bindViews()
        tvSelectedYear.text = selectedYear.toString()

        setupPeriodButtons()
        setupAnalyticsSwitches()
        setupYearSwitcher()
        setupCharts()
        loadData()
    }

    private fun bindViews() {
        btnPeriodToday = findViewById(R.id.btnPeriodToday)
        btnPeriodYesterday = findViewById(R.id.btnPeriodYesterday)
        btnPeriodSalary = findViewById(R.id.btnPeriodSalary)
        btnPeriodSinceFirstSalary = findViewById(R.id.btnPeriodSinceFirstSalary)
        btnPeriodCustomDate = findViewById(R.id.btnPeriodCustomDate)
        btnPeriod7Days = findViewById(R.id.btnPeriod7Days)
        btnPeriod30Days = findViewById(R.id.btnPeriod30Days)
        btnPeriodMonth = findViewById(R.id.btnPeriodMonth)
        btnPeriodYear = findViewById(R.id.btnPeriodYear)
        btnPeriodAll = findViewById(R.id.btnPeriodAll)

        tvReportPeriodTitle = findViewById(R.id.tvReportPeriodTitle)
        btnOpenPeriodJournal = findViewById(R.id.btnOpenPeriodJournal)
        tvReportBalance = findViewById(R.id.tvReportBalance)
        tvReportOpeningNote = findViewById(R.id.tvReportOpeningNote)
        tvReportIncome = findViewById(R.id.tvReportIncome)
        tvReportIncomeMeta = findViewById(R.id.tvReportIncomeMeta)
        tvReportExpense = findViewById(R.id.tvReportExpense)
        tvReportExpenseMeta = findViewById(R.id.tvReportExpenseMeta)
        tvReportExpenseShare = findViewById(R.id.tvReportExpenseShare)
        tvReportNet = findViewById(R.id.tvReportNet)
        tvReportAvgDaily = findViewById(R.id.tvReportAvgDaily)
        tvReportSavingsRate = findViewById(R.id.tvReportSavingsRate)

        cardSalaryCycle = findViewById(R.id.cardSalaryCycle)
        btnSalaryHistory = findViewById(R.id.btnSalaryHistory)
        tvSalaryCycleSubtitle = findViewById(R.id.tvSalaryCycleSubtitle)
        btnSalaryBasisOnly = findViewById(R.id.btnSalaryBasisOnly)
        btnSalaryBasisAll = findViewById(R.id.btnSalaryBasisAll)
        tvSalaryReceivedAmount = findViewById(R.id.tvSalaryReceivedAmount)
        tvSalarySpentAmount = findViewById(R.id.tvSalarySpentAmount)
        tvSalaryStatusBadge = findViewById(R.id.tvSalaryStatusBadge)
        viewSalaryProgressFill = findViewById(R.id.viewSalaryProgressFill)
        viewSalaryProgressEmpty = findViewById(R.id.viewSalaryProgressEmpty)
        tvSalaryDiffStatus = findViewById(R.id.tvSalaryDiffStatus)
        tvSalaryMetaExtra = findViewById(R.id.tvSalaryMetaExtra)

        cardGlobalSalary = findViewById(R.id.cardGlobalSalary)
        btnHeroModeDirect = findViewById(R.id.btnHeroModeDirect)
        btnHeroModeNetOther = findViewById(R.id.btnHeroModeNetOther)
        tvHeroSalarySubtitle = findViewById(R.id.tvHeroSalarySubtitle)
        tvHeroSalaryTotal = findViewById(R.id.tvHeroSalaryTotal)
        tvHeroSalaryMeta = findViewById(R.id.tvHeroSalaryMeta)
        tvHeroSalarySpentTitle = findViewById(R.id.tvHeroSalarySpentTitle)
        tvHeroSalarySpent = findViewById(R.id.tvHeroSalarySpent)
        tvHeroSalaryRemaining = findViewById(R.id.tvHeroSalaryRemaining)
        viewHeroProgressFill = findViewById(R.id.viewHeroProgressFill)
        viewHeroProgressEmpty = findViewById(R.id.viewHeroProgressEmpty)
        tvHeroSalaryModeNote = findViewById(R.id.tvHeroSalaryModeNote)
        btnToggleReconcile = findViewById(R.id.btnToggleReconcile)
        layoutReconcileDetails = findViewById(R.id.layoutReconcileDetails)
        tvReconcileContent = findViewById(R.id.tvReconcileContent)

        cardTrend = findViewById(R.id.cardTrend)
        ivTrendArrow = findViewById(R.id.ivTrendArrow)
        tvTrendText = findViewById(R.id.tvTrendText)
        layoutSmartInsights = findViewById(R.id.layoutSmartInsights)

        cardIncomePie = findViewById(R.id.cardIncomePie)
        cardExpensePie = findViewById(R.id.cardExpensePie)
        incomePieChart = findViewById(R.id.incomePieChart)
        expensePieChart = findViewById(R.id.expensePieChart)
        layoutIncomeBreakdown = findViewById(R.id.layoutIncomeBreakdown)
        layoutExpenseBreakdown = findViewById(R.id.layoutExpenseBreakdown)

        btnCashflowDay = findViewById(R.id.btnCashflowDay)
        btnCashflowWeek = findViewById(R.id.btnCashflowWeek)
        btnCashflowMonth = findViewById(R.id.btnCashflowMonth)
        cashflowChart = findViewById(R.id.cashflowChart)
        tvSelectedDayInfo = findViewById(R.id.tvSelectedDayInfo)

        btnModeMerchants = findViewById(R.id.btnModeMerchants)
        btnModeKeywords = findViewById(R.id.btnModeKeywords)
        tvMerchantChartTitle = findViewById(R.id.tvMerchantChartTitle)
        topMerchantsChart = findViewById(R.id.topMerchantsChart)
        etKeywordLookup = findViewById(R.id.etKeywordLookup)
        layoutQuickKeywordChips = findViewById(R.id.layoutQuickKeywordChips)
        layoutKeywordResult = findViewById(R.id.layoutKeywordResult)
        layoutMerchantList = findViewById(R.id.layoutMerchantList)

        weekdayChart = findViewById(R.id.weekdayChart)
        tvSelectedWeekdayInfo = findViewById(R.id.tvSelectedWeekdayInfo)
        hourlyChart = findViewById(R.id.hourlyChart)
        tvSelectedHourInfo = findViewById(R.id.tvSelectedHourInfo)

        yearlyBarChart = findViewById(R.id.yearlyBarChart)
        tvSelectedYear = findViewById(R.id.tvSelectedYear)
        tvSelectedMonthInfo = findViewById(R.id.tvSelectedMonthInfo)
        tvYearlyNote = findViewById(R.id.tvYearlyNote)
        progressBar = findViewById(R.id.progressBar)
    }

    private fun setupPeriodButtons() {
        val periodMap = mapOf(
            "today" to btnPeriodToday,
            "yesterday" to btnPeriodYesterday,
            "salary" to btnPeriodSalary,
            "since_first_salary" to btnPeriodSinceFirstSalary,
            "7d" to btnPeriod7Days,
            "30d" to btnPeriod30Days,
            "month" to btnPeriodMonth,
            "year" to btnPeriodYear,
            "all" to btnPeriodAll
        )

        periodMap.forEach { (periodKey, button) ->
            button.setOnClickListener {
                if ((periodKey == "salary" || periodKey == "since_first_salary") &&
                    allTransactions.none { StatisticsAnalyticsHelper.isSalaryTransaction(it) }
                ) {
                    Toast.makeText(
                        this,
                        "Транзакцій із категорією «Зарплата» ще немає",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                if (selectedPeriod != periodKey || periodKey == "salary") {
                    if (periodKey != "salary") selectedSalaryTransactionId = null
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

        tvReportBalance.setOnClickListener {
            isRecordedBalanceVisible = !isRecordedBalanceVisible
            updateRecordedBalanceUI()
            updateGlobalSalaryCard()
            updateCashflowSelectedInfo(lastSelectedCashflowBucket)
        }

        btnOpenPeriodJournal.setOnClickListener {
            showTransactionsDialog(
                title = tvReportPeriodTitle.text.toString(),
                transactions = currentFiltered
            )
        }

        updatePeriodButtonStyles(periodMap)
    }

    private fun setupAnalyticsSwitches() {
        btnSalaryBasisOnly.setOnClickListener {
            salaryCycleSalaryOnly = true
            updateToggleStyle(btnSalaryBasisOnly, btnSalaryBasisAll, true)
            updateSalaryCycleCard()
        }
        btnSalaryBasisAll.setOnClickListener {
            salaryCycleSalaryOnly = false
            updateToggleStyle(btnSalaryBasisOnly, btnSalaryBasisAll, false)
            updateSalaryCycleCard()
        }

        btnHeroModeDirect.setOnClickListener {
            heroSalaryDirectMode = true
            updateToggleStyle(btnHeroModeDirect, btnHeroModeNetOther, true)
            updateGlobalSalaryCard()
        }
        btnHeroModeNetOther.setOnClickListener {
            heroSalaryDirectMode = false
            updateToggleStyle(btnHeroModeDirect, btnHeroModeNetOther, false)
            updateGlobalSalaryCard()
        }

        btnToggleReconcile.setOnClickListener {
            isReconcileExpanded = !isReconcileExpanded
            layoutReconcileDetails.visibility = if (isReconcileExpanded) View.VISIBLE else View.GONE
            btnToggleReconcile.text = if (isReconcileExpanded) {
                "Сховати звірку балансу ▲"
            } else {
                "Показати звірку балансу ▼"
            }
        }

        val cashflowButtons = listOf(
            CashflowGranularity.DAY to btnCashflowDay,
            CashflowGranularity.WEEK to btnCashflowWeek,
            CashflowGranularity.MONTH to btnCashflowMonth
        )
        cashflowButtons.forEach { (gran, btn) ->
            btn.setOnClickListener {
                if (cashflowGranularity != gran) {
                    cashflowGranularity = gran
                    updateCashflowToggleStyles()
                    buildCashflowChart(currentFiltered)
                }
            }
        }
        updateCashflowToggleStyles()

        btnModeMerchants.setOnClickListener {
            merchantMode = true
            updateToggleStyle(btnModeMerchants, btnModeKeywords, true)
            buildMerchantSection(currentFiltered)
        }
        btnModeKeywords.setOnClickListener {
            merchantMode = false
            updateToggleStyle(btnModeMerchants, btnModeKeywords, false)
            buildMerchantSection(currentFiltered)
        }

        etKeywordLookup.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (etKeywordLookup.hasFocus()) hasUserEditedKeyword = true
                renderKeywordLookup(currentFiltered.filter { it.type == "expense" })
            }
        })
        etKeywordLookup.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                renderKeywordLookup(currentFiltered.filter { it.type == "expense" })
                true
            } else {
                false
            }
        }
    }

    private fun updateToggleStyle(first: Button, second: Button, firstActive: Boolean) {
        if (firstActive) {
            first.setBackgroundResource(R.drawable.bg_glossy_green)
            first.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
            second.setBackgroundResource(R.drawable.bg_glossy_outline)
            second.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        } else {
            first.setBackgroundResource(R.drawable.bg_glossy_outline)
            first.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            second.setBackgroundResource(R.drawable.bg_glossy_green)
            second.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
        }
    }

    private fun updateCashflowToggleStyles() {
        listOf(
            CashflowGranularity.DAY to btnCashflowDay,
            CashflowGranularity.WEEK to btnCashflowWeek,
            CashflowGranularity.MONTH to btnCashflowMonth
        ).forEach { (gran, btn) ->
            if (gran == cashflowGranularity) {
                btn.setBackgroundResource(R.drawable.bg_glossy_green)
                btn.setTextColor(ContextCompat.getColor(this, R.color.white_soft))
            } else {
                btn.setBackgroundResource(R.drawable.bg_glossy_outline)
                btn.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }
    }

    private fun showCustomDatePicker(periodMap: Map<String, Button>) {
        val calendar = Calendar.getInstance(kyivTz)
        if (selectedCustomDateMillis != null) {
            calendar.timeInMillis = selectedCustomDateMillis!!
        }

        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, month, day ->
                val chosenCal = Calendar.getInstance(kyivTz).apply {
                    set(year, month, day, 0, 0, 0)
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
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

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
        val gridColor = ContextCompat.getColor(this, R.color.chart_grid)
        val textSecondary = ContextCompat.getColor(this, R.color.text_secondary)
        val textPrimary = ContextCompat.getColor(this, R.color.text_primary)

        listOf(incomePieChart, expensePieChart).forEach { chart ->
            chart.description.isEnabled = false
            chart.isDrawHoleEnabled = true
            chart.holeRadius = 56f
            chart.transparentCircleRadius = 61f
            chart.setHoleColor(Color.TRANSPARENT)
            chart.setDrawCenterText(true)
            chart.setCenterTextSize(14f)
            chart.setCenterTextColor(textPrimary)
            chart.setUsePercentValues(true)
            chart.setDrawEntryLabels(false)
            chart.legend.isEnabled = false
            chart.setExtraOffsets(8f, 8f, 8f, 8f)
        }

        listOf(weekdayChart, yearlyBarChart).forEach { chart ->
            chart.description.isEnabled = false
            chart.setDrawGridBackground(false)
            chart.setDrawBarShadow(false)
            chart.setPinchZoom(false)
            chart.isDoubleTapToZoomEnabled = false
            chart.axisRight.isEnabled = false
            chart.axisLeft.axisMinimum = 0f
            chart.axisLeft.gridColor = gridColor
            chart.axisLeft.textColor = textSecondary
            chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
            chart.xAxis.setDrawGridLines(false)
            chart.xAxis.granularity = 1f
            chart.xAxis.textColor = textSecondary
            chart.legend.textColor = textPrimary
        }

        cashflowChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            setDrawBarShadow(false)
            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            drawOrder = arrayOf(CombinedChart.DrawOrder.BAR, CombinedChart.DrawOrder.LINE)
            axisRight.isEnabled = false
            axisLeft.gridColor = gridColor
            axisLeft.textColor = textSecondary
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            xAxis.textColor = textSecondary
            legend.textColor = textPrimary
        }

        topMerchantsChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            setDrawBarShadow(false)
            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            legend.isEnabled = false
            axisLeft.isEnabled = false
            axisRight.isEnabled = true
            axisRight.axisMinimum = 0f
            axisRight.gridColor = gridColor
            axisRight.textColor = textSecondary
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            xAxis.textColor = textPrimary
        }

        hourlyChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            legend.isEnabled = false
            axisRight.isEnabled = false
            axisLeft.axisMinimum = 0f
            axisLeft.gridColor = gridColor
            axisLeft.textColor = textSecondary
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            xAxis.textColor = textSecondary
            xAxis.setAvoidFirstLastClipping(true)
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
                openingBalanceTx = StatisticsAnalyticsHelper.findOpeningBalanceTransaction(allTransactions)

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

    private fun startOfDayMillis(day: LocalDate): Long =
        day.atStartOfDay(kyivZone).toInstant().toEpochMilli()

    private fun endOfDayMillis(day: LocalDate): Long =
        day.atTime(23, 59, 59, 999_000_000).atZone(kyivZone).toInstant().toEpochMilli()

    private fun getFilteredTransactionsForPeriod(): PeriodReportData {
        val now = System.currentTimeMillis()
        val asOf = StatisticsAnalyticsHelper.getAsOfMillis(allTransactions, now)
        val today = StatisticsAnalyticsHelper.toLocalDate(now)

        return when (selectedPeriod) {
            "today" -> {
                tvReportPeriodTitle.text = "Звіт за сьогодні"
                val start = startOfDayMillis(today)
                val end = endOfDayMillis(today)
                PeriodReportData(allTransactions.filter { it.date in start..end }, 1, end)
            }

            "yesterday" -> {
                val y = today.minusDays(1)
                val dateStr = SimpleDateFormat("dd MMMM yyyy", ukLocale).apply {
                    timeZone = kyivTz
                }.format(Date(startOfDayMillis(y)))
                tvReportPeriodTitle.text = "Звіт за $dateStr"
                val start = startOfDayMillis(y)
                val end = endOfDayMillis(y)
                PeriodReportData(allTransactions.filter { it.date in start..end }, 1, end)
            }

            "custom_date" -> {
                val targetMillis = selectedCustomDateMillis ?: now
                val targetDay = StatisticsAnalyticsHelper.toLocalDate(targetMillis)
                val dateStr = SimpleDateFormat("dd MMMM yyyy", ukLocale).apply {
                    timeZone = kyivTz
                }.format(Date(startOfDayMillis(targetDay)))
                tvReportPeriodTitle.text = "Звіт за $dateStr"
                val start = startOfDayMillis(targetDay)
                val end = endOfDayMillis(targetDay)
                PeriodReportData(allTransactions.filter { it.date in start..end }, 1, end)
            }

            "salary" -> {
                val cycles = StatisticsAnalyticsHelper.computeSalaryCycles(allTransactions, now)
                val targetCycle = cycles.find { cycle ->
                    selectedSalaryTransactionId != null &&
                            cycle.salaryTxs.any { it.id == selectedSalaryTransactionId }
                } ?: cycles.firstOrNull()

                if (targetCycle == null) {
                    tvReportPeriodTitle.text = "З останньої ЗП"
                    PeriodReportData(emptyList(), 1, asOf)
                } else {
                    val shortFmt = formatShortDate(targetCycle.startDateMillis)
                    tvReportPeriodTitle.text = if (targetCycle.isCurrent) {
                        "Із ЗП від $shortFmt"
                    } else {
                        "Цикл ЗП: $shortFmt – ${formatShortDate(targetCycle.endDateMillis)}"
                    }
                    val filtered = allTransactions.filter {
                        it.date in targetCycle.startDateMillis..targetCycle.endDateMillis
                    }
                    PeriodReportData(filtered, targetCycle.daysSpan, targetCycle.endDateMillis)
                }
            }

            "since_first_salary" -> {
                val firstSalary = allTransactions
                    .filter { StatisticsAnalyticsHelper.isSalaryTransaction(it) }
                    .minByOrNull { it.date }
                if (firstSalary == null) {
                    tvReportPeriodTitle.text = "З 1-ї ЗП"
                    PeriodReportData(emptyList(), 1, asOf)
                } else {
                    val firstDay = StatisticsAnalyticsHelper.toLocalDate(firstSalary.date)
                    val endDay = StatisticsAnalyticsHelper.toLocalDate(asOf)
                    val daysSpan = max(1, (endDay.toEpochDay() - firstDay.toEpochDay()).toInt() + 1)
                    tvReportPeriodTitle.text = "Із 1-ї ЗП (${formatShortDate(firstSalary.date)})"
                    val filtered = allTransactions.filter { it.date in firstSalary.date..asOf }
                    PeriodReportData(filtered, daysSpan, asOf)
                }
            }

            "7d" -> {
                tvReportPeriodTitle.text = "Звіт за останні 7 днів"
                val start = startOfDayMillis(today.minusDays(6))
                val end = endOfDayMillis(today)
                PeriodReportData(allTransactions.filter { it.date in start..end }, 7, end)
            }

            "30d" -> {
                tvReportPeriodTitle.text = "Звіт за останні 30 днів"
                val start = startOfDayMillis(today.minusDays(29))
                val end = endOfDayMillis(today)
                PeriodReportData(allTransactions.filter { it.date in start..end }, 30, end)
            }

            "month" -> {
                val monthName = SimpleDateFormat("LLLL yyyy", ukLocale).apply {
                    timeZone = kyivTz
                }.format(Date(now)).replaceFirstChar { it.uppercase() }
                tvReportPeriodTitle.text = "Звіт за $monthName"
                val start = startOfDayMillis(today.withDayOfMonth(1))
                val end = endOfDayMillis(today.withDayOfMonth(today.lengthOfMonth()))
                val daysPassed = max(1, today.dayOfMonth)
                PeriodReportData(allTransactions.filter { it.date in start..end }, daysPassed, end)
            }

            "year" -> {
                tvReportPeriodTitle.text = "Звіт за ${today.year} рік"
                val start = startOfDayMillis(LocalDate.of(today.year, 1, 1))
                val end = endOfDayMillis(LocalDate.of(today.year, 12, 31))
                val daysPassed = max(1, today.dayOfYear)
                PeriodReportData(allTransactions.filter { it.date in start..end }, daysPassed, end)
            }

            else -> {
                tvReportPeriodTitle.text = "Звіт за весь період"
                val daysSpan = StatisticsAnalyticsHelper.getCalendarDaySpan(allTransactions)
                PeriodReportData(allTransactions, daysSpan, asOf)
            }
        }
    }

    private fun refreshPeriodAnalytics() {
        val reportData = getFilteredTransactionsForPeriod()
        val filtered = reportData.transactions
        currentFiltered = filtered
        val daysCount = reportData.daysCount

        recordedBalance = StatisticsAnalyticsHelper.getLedgerBalance(
            allTransactions,
            reportData.periodEndMillis
        )
        updateRecordedBalanceUI()

        val earnedIncomes = filtered.filter {
            it.type == "income" && !StatisticsAnalyticsHelper.isOpeningBalance(it, openingBalanceTx)
        }
        val expenses = filtered.filter { it.type == "expense" }

        val totalIncome = earnedIncomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val netResult = totalIncome - totalExpense
        val avgIncome = if (earnedIncomes.isNotEmpty()) totalIncome / earnedIncomes.size else 0.0
        val avgExpense = if (expenses.isNotEmpty()) totalExpense / expenses.size else 0.0
        val avgDailyExpense = if (daysCount > 0) totalExpense / daysCount else 0.0

        val openingInPeriod = openingBalanceTx != null && filtered.any {
            StatisticsAnalyticsHelper.isOpeningBalance(it, openingBalanceTx)
        }
        if (openingInPeriod) {
            val op = openingBalanceTx!!
            tvReportOpeningNote.visibility = View.VISIBLE
            val balTxt = if (isRecordedBalanceVisible) formatMoney(op.amount) else "••••• ₴"
            tvReportOpeningNote.text =
                "Стартовий запис «${op.comment}» (${formatShortDate(op.date)}: $balTxt) враховано в балансі, але не в доходах."
        } else {
            tvReportOpeningNote.visibility = View.GONE
        }

        btnOpenPeriodJournal.text = "Журнал (${filtered.size})"

        tvReportIncome.text = "+ ${formatMoney(totalIncome)}"
        tvReportIncomeMeta.text = "${earnedIncomes.size} оп. • сер. ${formatMoney(avgIncome)}"

        tvReportExpense.text = "- ${formatMoney(totalExpense)}"
        tvReportExpenseMeta.text = "${expenses.size} оп. • сер. ${formatMoney(avgExpense)}"

        if (totalIncome > 0.0) {
            val expShare = (totalExpense / totalIncome) * 100.0
            tvReportExpenseShare.visibility = View.VISIBLE
            tvReportExpenseShare.text = String.format(Locale.US, "%.0f%% від доходу", expShare)
        } else {
            tvReportExpenseShare.visibility = View.GONE
        }

        if (netResult >= 0.0) {
            tvReportNet.text = "+ ${formatMoney(netResult)}"
            tvReportNet.setTextColor(ContextCompat.getColor(this, R.color.dark_green))
        } else {
            tvReportNet.text = "- ${formatMoney(abs(netResult))}"
            tvReportNet.setTextColor(ContextCompat.getColor(this, R.color.dark_red))
        }

        tvReportAvgDaily.text = formatMoney(avgDailyExpense)

        if (totalIncome > 0.0) {
            val savingsRate = ((totalIncome - totalExpense) / totalIncome) * 100.0
            tvReportSavingsRate.text = String.format(Locale.US, "Норма заощаджень: %.1f%%", savingsRate)
            tvReportSavingsRate.setTextColor(
                ContextCompat.getColor(
                    this,
                    when {
                        savingsRate >= 20.0 -> R.color.dark_green
                        savingsRate < 0.0 -> R.color.dark_red
                        else -> R.color.text_muted
                    }
                )
            )
        } else {
            tvReportSavingsRate.text = "Норма заощаджень: —"
            tvReportSavingsRate.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
        }

        updateSalaryCycleCard()
        updateGlobalSalaryCard()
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
            transactions = earnedIncomes,
            type = "income",
            chart = incomePieChart,
            cardView = cardIncomePie,
            breakdownContainer = layoutIncomeBreakdown,
            palette = incomePalette,
            centerLabel = "Доходи"
        )
        buildCashflowChart(filtered)
        buildMerchantSection(filtered)
        buildTimePatternCharts(filtered)
    }

    private fun updateRecordedBalanceUI() {
        tvReportBalance.text = if (isRecordedBalanceVisible) {
            formatMoney(recordedBalance)
        } else {
            "••••• ₴"
        }
        val op = openingBalanceTx
        if (tvReportOpeningNote.visibility == View.VISIBLE && op != null) {
            val balTxt = if (isRecordedBalanceVisible) formatMoney(op.amount) else "••••• ₴"
            tvReportOpeningNote.text =
                "Стартовий запис «${op.comment}» (${formatShortDate(op.date)}: $balTxt) враховано в балансі, але не в доходах."
        }
    }

    private fun updateSalaryCycleCard() {
        val cycles = StatisticsAnalyticsHelper.computeSalaryCycles(
            allTransactions,
            System.currentTimeMillis()
        )
        if (cycles.isEmpty()) {
            cardSalaryCycle.visibility = View.GONE
            return
        }

        val cycle = cycles.find { c ->
            selectedSalaryTransactionId != null &&
                    c.salaryTxs.any { it.id == selectedSalaryTransactionId }
        } ?: cycles.first()

        val basisBudget = if (salaryCycleSalaryOnly) cycle.salaryAmount else cycle.totalBudget
        val diff = basisBudget - cycle.totalSpent
        val pct = if (basisBudget > 0.0) (cycle.totalSpent / basisBudget) * 100.0 else 0.0

        cardSalaryCycle.visibility = View.VISIBLE
        btnSalaryHistory.text = if (cycles.size > 1) "Історія (${cycles.size})" else "Деталі"

        val startStr = formatDateTime(cycle.startDateMillis)
        tvSalaryCycleSubtitle.text = if (cycle.isCurrent) {
            "Отримано $startStr • минуло ${cycle.daysSpan} дн."
        } else {
            "Період ${formatShortDate(cycle.startDateMillis)} – ${formatShortDate(cycle.endDateMillis)} (${cycle.daysSpan} дн.)"
        }

        tvSalaryReceivedAmount.text = if (cycle.extraIncome > 0.0) {
            String.format(Locale.US, "+ %.2f ₴ (+%.0f інше)", cycle.salaryAmount, cycle.extraIncome)
        } else {
            "+ ${formatMoney(cycle.salaryAmount)}"
        }
        tvSalarySpentAmount.text = "- ${formatMoney(cycle.totalSpent)}"

        val basisLabel = if (salaryCycleSalaryOnly) "від ЗП" else "бюджету"
        if (diff >= 0.0) {
            tvSalaryDiffStatus.text = String.format(
                Locale.US,
                "Залишок +%.2f ₴ (%.1f%% %s)",
                diff, pct, basisLabel
            )
            tvSalaryDiffStatus.setTextColor(ContextCompat.getColor(this, R.color.dark_green))
        } else {
            tvSalaryDiffStatus.text = String.format(
                Locale.US,
                "Перевитрата -%.2f ₴ (%.1f%% %s)",
                abs(diff), pct, basisLabel
            )
            tvSalaryDiffStatus.setTextColor(ContextCompat.getColor(this, R.color.dark_red))
        }

        val (statusText, barColor) = when {
            pct > 100.0 -> "Перевитрата" to ContextCompat.getColor(this, R.color.dark_red)
            pct >= 80.0 -> "Увага 80–100%" to Color.parseColor("#EF6C00")
            else -> "В межах" to ContextCompat.getColor(this, R.color.dark_green)
        }
        tvSalaryStatusBadge.text = statusText
        tvSalaryStatusBadge.setTextColor(barColor)
        tvSalaryStatusBadge.background = roundedRect(ColorUtils.setAlphaComponent(barColor, 32), 50f)

        tvSalaryMetaExtra.text =
            "${cycle.expenseCount} покупок • сер. ${formatMoney(cycle.dailyAvg)}/день"

        applyProgressBar(viewSalaryProgressFill, viewSalaryProgressEmpty, pct, barColor)
    }

    private fun updateGlobalSalaryCard() {
        val summary = StatisticsAnalyticsHelper.computeGlobalSalarySummary(
            allTransactions,
            System.currentTimeMillis()
        )
        val firstSal = summary.firstSalaryDateMillis
        if (firstSal == null || summary.salaryCount == 0) {
            cardGlobalSalary.visibility = View.GONE
            return
        }
        cardGlobalSalary.visibility = View.VISIBLE

        tvHeroSalarySubtitle.text =
            "Період із ${formatShortDate(firstSal)} по ${formatShortDate(summary.asOfMillis)}"
        tvHeroSalaryTotal.text = "+ ${formatMoney(summary.salaryTotal)}"
        tvHeroSalaryMeta.text =
            "${summary.salaryCount} випл. • сер. ${formatMoney(summary.salaryAvg)}"

        val spent = if (heroSalaryDirectMode) summary.directSpent else summary.netOfOtherSpent
        val rem = summary.salaryTotal - spent
        val pct = if (summary.salaryTotal > 0.0) (spent / summary.salaryTotal) * 100.0 else 0.0

        tvHeroSalarySpentTitle.text = if (heroSalaryDirectMode) "Усі витрати" else "Витрати − надх."
        tvHeroSalarySpent.text = "- ${formatMoney(spent)}"
        tvHeroSalaryRemaining.text = if (rem >= 0.0) {
            "+ ${formatMoney(rem)}"
        } else {
            "- ${formatMoney(abs(rem))}"
        }
        tvHeroSalaryRemaining.setTextColor(
            ContextCompat.getColor(this, if (rem >= 0.0) R.color.dark_green else R.color.dark_red)
        )

        val barColor = when {
            pct > 100.0 -> ContextCompat.getColor(this, R.color.dark_red)
            pct >= 80.0 -> Color.parseColor("#EF6C00")
            else -> ContextCompat.getColor(this, R.color.dark_green)
        }
        applyProgressBar(viewHeroProgressFill, viewHeroProgressEmpty, pct, barColor)

        tvHeroSalaryModeNote.text = if (heroSalaryDirectMode) {
            String.format(
                Locale.US,
                "Пряме порівняння: витрачено %.1f%% від усіх ЗП (окремі надходження %s не відняті).",
                pct, formatMoney(summary.otherIncomeSinceSalary)
            )
        } else {
            String.format(
                Locale.US,
                "Витрати %s − інші надходження %s = %s (%.1f%% від ЗП).",
                formatMoney(summary.expensesSinceSalary),
                formatMoney(summary.otherIncomeSinceSalary),
                formatMoney(summary.netOfOtherSpent),
                pct
            )
        }

        val maskOrShow: (Double) -> String = { amount ->
            if (isRecordedBalanceVisible) formatMoney(amount) else "••••• ₴"
        }
        val reconcileOk = abs(summary.reconciliationDiff) < 0.01
        tvReconcileContent.text = buildString {
            appendLine("• Баланс до 1-ї ЗП: ${maskOrShow(summary.balanceBeforeFirstSalary)}")
            appendLine("• Усього ЗП (${summary.salaryCount} випл.): +${formatMoney(summary.salaryTotal)}")
            appendLine("  (мін ${formatMoney(summary.salaryMin)} / макс ${formatMoney(summary.salaryMax)})")
            appendLine("• Інші надходження з 1-ї ЗП: +${formatMoney(summary.otherIncomeSinceSalary)} (${summary.otherIncomeSinceSalaryCount} оп.)")
            appendLine("• Витрати з 1-ї ЗП: -${formatMoney(summary.expensesSinceSalary)} (${summary.expensesSinceSalaryCount} оп.)")
            appendLine("• Поточний баланс журналу: ${maskOrShow(summary.currentBalance)}")
            append(
                if (reconcileOk) "✓ Звірка зійшлася (Δ = 0.00 ₴)"
                else String.format(Locale.US, "⚠ Розбіжність: Δ = %.2f ₴", summary.reconciliationDiff)
            )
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

        if (netResult >= 0.0) {
            val savingsRate =
                if (totalIncome > 0.0) ((netResult / totalIncome) * 100.0).toInt() else 100
            ivTrendArrow.setImageResource(R.drawable.ic_arrow_up_flat)
            ivTrendArrow.setColorFilter(ContextCompat.getColor(this, R.color.dark_green))
            tvTrendText.text = String.format(
                Locale.US,
                "Профіцит +%.2f ₴ (збережено %d%% заробленого доходу).",
                netResult,
                savingsRate
            )
        } else {
            ivTrendArrow.setImageResource(R.drawable.ic_arrow_down_flat)
            ivTrendArrow.setColorFilter(ContextCompat.getColor(this, R.color.dark_red))
            tvTrendText.text = String.format(
                Locale.US,
                "Витрати перевищують доходи на %.2f ₴.",
                abs(netResult)
            )
        }

        val insights = StatisticsAnalyticsHelper.computeSmartInsights(
            filteredTransactions = transactions,
            allTransactions = allTransactions,
            opening = openingBalanceTx,
            formatMoney = { formatMoney(it) },
            formatShortDate = { formatShortDate(it) }
        )

        val density = resources.displayMetrics.density
        layoutSmartInsights.removeAllViews()
        val chipBg = ContextCompat.getColor(this, R.color.chip_background)
        val chipStroke = ContextCompat.getColor(this, R.color.chip_stroke)

        for (i in insights.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (i > 0) topMargin = (8 * density).toInt()
                }
            }

            for (j in 0..1) {
                val item = insights.getOrNull(i + j)
                if (item != null) {
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(
                            (10 * density).toInt(),
                            (9 * density).toInt(),
                            (10 * density).toInt(),
                            (9 * density).toInt()
                        )
                        background = GradientDrawable().apply {
                            cornerRadius = 12f * density
                            setColor(chipBg)
                            setStroke((1 * density).toInt().coerceAtLeast(1), chipStroke)
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
                        ).apply {
                            if (j == 0) marginEnd = (4 * density).toInt()
                            else marginStart = (4 * density).toInt()
                        }
                    }

                    val tvTitle = TextView(this).apply {
                        text = item.title
                        textSize = 11f
                        setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
                    }
                    val valColor = when (item.isPositive) {
                        true -> R.color.dark_green
                        false -> R.color.dark_red
                        null -> R.color.text_primary
                    }
                    val tvVal = TextView(this).apply {
                        text = item.value
                        textSize = 13.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(ContextCompat.getColor(this@StatisticsActivity, valColor))
                        setPadding(0, (2 * density).toInt(), 0, 0)
                    }
                    val tvSub = TextView(this).apply {
                        text = item.subtitle
                        textSize = 11f
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
                        setPadding(0, (2 * density).toInt(), 0, 0)
                    }

                    card.addView(tvTitle)
                    card.addView(tvVal)
                    card.addView(tvSub)
                    row.addView(card)
                }
            }
            layoutSmartInsights.addView(row)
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
        val grouped = transactions.filter { it.type == type }
            .groupBy { it.category }
            .mapValues { it.value }
            .filter { entry -> entry.value.sumOf { t -> t.amount } > 0.0 }
            .toList()
            .sortedByDescending { entry -> entry.second.sumOf { t -> t.amount } }

        if (grouped.isEmpty()) {
            cardView.visibility = View.GONE
            return
        }
        cardView.visibility = View.VISIBLE

        val totalSum = grouped.sumOf { entry -> entry.second.sumOf { t -> t.amount } }
        val entries = ArrayList<PieEntry>()
        val sliceColors = ArrayList<Int>()

        grouped.forEachIndexed { index, (category, catTxs) ->
            entries.add(PieEntry(catTxs.sumOf { it.amount }.toFloat(), category))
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

        chart.centerText = "$centerLabel\n${formatMoney(totalSum)}"
        chart.data = data
        chart.highlightValues(null)
        chart.invalidate()
        chart.animateY(450)

        breakdownContainer.removeAllViews()
        val density = resources.displayMetrics.density
        val dividerColor = ContextCompat.getColor(this, R.color.divider_color)

        grouped.forEachIndexed { index, (category, catTxs) ->
            val color = sliceColors[index]
            val amount = catTxs.sumOf { it.amount }
            val percent = if (totalSum > 0.0) (amount / totalSum) * 100.0 else 0.0

            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
                setOnClickListener { chart.highlightValue(index.toFloat(), 0, false) }
                setOnLongClickListener {
                    showTransactionsDialog("Категорія: $category", catTxs)
                    true
                }
            }

            val topLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (12 * density).toInt(), (12 * density).toInt()
                ).apply { marginEnd = (10 * density).toInt() }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }

            val nameCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvCatName = TextView(this).apply {
                text = category
                textSize = 14.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }
            val tvCatCount = TextView(this).apply {
                text = String.format(Locale.US, "%d оп. • %.1f%%", catTxs.size, percent)
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            }
            nameCol.addView(tvCatName)
            nameCol.addView(tvCatCount)

            val tvCatAmount = TextView(this).apply {
                text = formatMoney(amount)
                textSize = 14.5f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }

            val btnChecks = TextView(this).apply {
                text = "Чеки"
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
                setPadding(
                    (8 * density).toInt(), (3 * density).toInt(),
                    (8 * density).toInt(), (3 * density).toInt()
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = (8 * density).toInt() }
                background = roundedRect(
                    ColorUtils.setAlphaComponent(
                        ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green), 26
                    ),
                    50f
                )
                setOnClickListener {
                    showTransactionsDialog("Категорія: $category", catTxs)
                }
            }

            topLine.addView(dot)
            topLine.addView(nameCol)
            topLine.addView(tvCatAmount)
            topLine.addView(btnChecks)

            val progressBg = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (5 * density).toInt()
                ).apply { topMargin = (6 * density).toInt() }
                background = roundedRect(dividerColor, 8f)
            }

            val fraction = (percent / 100.0).toFloat().coerceIn(0.02f, 1f)
            progressBg.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, fraction)
                background = roundedRect(color, 8f)
            })
            progressBg.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, (1f - fraction).coerceAtLeast(0f)
                )
            })

            rowLayout.addView(topLine)
            rowLayout.addView(progressBg)
            breakdownContainer.addView(rowLayout)
        }
    }

    private fun buildCashflowChart(transactions: List<Transaction>) {
        val buckets = StatisticsAnalyticsHelper.computeCashflowBuckets(
            filteredTransactions = transactions,
            allTransactions = allTransactions,
            opening = openingBalanceTx,
            granularity = cashflowGranularity,
            nowMillis = System.currentTimeMillis()
        )
        lastSelectedCashflowBucket = null

        if (buckets.isEmpty()) {
            cashflowChart.clear()
            tvSelectedDayInfo.text = "Немає операцій за обраний період"
            return
        }

        val incomeEntries = ArrayList<BarEntry>()
        val expenseEntries = ArrayList<BarEntry>()
        val balanceEntries = ArrayList<Entry>()
        val labels = ArrayList<String>()

        buckets.forEachIndexed { idx, bucket ->
            labels.add(bucket.label)
            incomeEntries.add(BarEntry(idx.toFloat(), bucket.income.toFloat()))
            expenseEntries.add(BarEntry(idx.toFloat(), bucket.expense.toFloat()))
            balanceEntries.add(Entry(idx + 0.5f, bucket.balanceAtEnd.toFloat()))
        }

        val incomeSet = BarDataSet(incomeEntries, "Дохід").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green)
            setDrawValues(false)
        }
        val expenseSet = BarDataSet(expenseEntries, "Витрата").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red)
            setDrawValues(false)
        }

        val barWidth = 0.32f
        val barSpace = 0.04f
        val groupSpace = 0.28f
        val barData = BarData(incomeSet, expenseSet).apply {
            this.barWidth = barWidth
        }
        barData.groupBars(0f, groupSpace, barSpace)

        val balanceColor = if (isDarkTheme()) {
            Color.parseColor("#60A5FA")
        } else {
            Color.parseColor("#2563EB")
        }
        val lineSet = LineDataSet(balanceEntries, "Баланс").apply {
            color = balanceColor
            lineWidth = 2.4f
            setCircleColor(balanceColor)
            circleRadius = if (buckets.size > 35) 0f else 3.2f
            setDrawCircles(buckets.size <= 35)
            setDrawCircleHole(false)
            setDrawValues(false)
            mode = LineDataSet.Mode.LINEAR
        }

        val combinedData = CombinedData().apply {
            setData(barData)
            setData(LineData(lineSet))
        }

        val minBalance = buckets.minOf { it.balanceAtEnd }
        cashflowChart.fitScreen()
        if (minBalance < 0.0) {
            cashflowChart.axisLeft.resetAxisMinimum()
        } else {
            cashflowChart.axisLeft.axisMinimum = 0f
        }
        cashflowChart.data = combinedData
        cashflowChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        cashflowChart.xAxis.setCenterAxisLabels(true)
        cashflowChart.xAxis.axisMinimum = 0f
        cashflowChart.xAxis.axisMaximum = labels.size.toFloat()

        cashflowChart.setVisibleXRangeMaximum(7f)
        cashflowChart.moveViewToX(max(0f, labels.size - 7f))

        tvSelectedDayInfo.text = "Натисніть на стовпчик або точку для деталей"
        cashflowChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val rawIdx = e?.x?.toInt() ?: return
                val idx = rawIdx.coerceIn(0, buckets.lastIndex)
                lastSelectedCashflowBucket = buckets[idx]
                updateCashflowSelectedInfo(lastSelectedCashflowBucket)
            }

            override fun onNothingSelected() {
                lastSelectedCashflowBucket = null
                tvSelectedDayInfo.text = "Натисніть на стовпчик або точку для деталей"
            }
        })

        cashflowChart.invalidate()
        cashflowChart.animateY(400)
    }

    private fun updateCashflowSelectedInfo(bucket: CashflowBucket?) {
        if (bucket == null) return
        val balText = if (isRecordedBalanceVisible) formatMoney(bucket.balanceAtEnd) else "••••• ₴"
        tvSelectedDayInfo.text =
            "${bucket.label}: +${formatMoney(bucket.income)} | -${formatMoney(bucket.expense)} | Баланс: $balText"
    }

    private fun buildMerchantSection(transactions: List<Transaction>) {
        val expenses = transactions.filter { it.type == "expense" }
        tvMerchantChartTitle.text = if (merchantMode) {
            "Топ-10 магазинів / закладів за витратами"
        } else {
            "Топ-10 ключових слів у коментарях"
        }

        val ranked = StatisticsAnalyticsHelper.computeEntityStats(expenses, merchantMode)
        val top10 = ranked.take(10)

        if (top10.isEmpty()) {
            topMerchantsChart.clear()
            topMerchantsChart.invalidate()
        } else {
            // У HorizontalBarChart індекс 0 знизу -> перевертаємо, щоб №1 був зверху
            val reversed = top10.reversed()
            val entries = reversed.mapIndexed { idx, stat ->
                BarEntry(idx.toFloat(), stat.sum.toFloat())
            }
            val labels = reversed.map { stat ->
                if (stat.name.length > 15) stat.name.take(14) + "…" else stat.name
            }

            val dataSet = BarDataSet(entries, "Витрачено").apply {
                color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green)
                valueTextColor = ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary)
                valueTextSize = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        return String.format(Locale.US, "%.0f", value)
                    }
                }
            }

            topMerchantsChart.data = BarData(dataSet).apply { barWidth = 0.65f }
            topMerchantsChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            topMerchantsChart.xAxis.labelCount = labels.size
            topMerchantsChart.xAxis.axisMinimum = -0.5f
            topMerchantsChart.xAxis.axisMaximum = labels.size - 0.5f
            topMerchantsChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: Highlight?) {
                    val idx = e?.x?.toInt() ?: return
                    val stat = reversed.getOrNull(idx) ?: return
                    showTransactionsDialog(stat.name, stat.transactions)
                }
                override fun onNothingSelected() = Unit
            })
            topMerchantsChart.invalidate()
            topMerchantsChart.animateY(400)
        }

        // Рейтинг Топ-15
        layoutMerchantList.removeAllViews()
        val density = resources.displayMetrics.density
        val top15 = ranked.take(15)
        if (top15.isEmpty()) {
            layoutMerchantList.addView(TextView(this).apply {
                text = "Немає витрат із коментарями за обраний період"
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
                setPadding(0, (6 * density).toInt(), 0, (4 * density).toInt())
            })
        } else {
            val dividerColor = ContextCompat.getColor(this, R.color.divider_color)
            top15.forEachIndexed { idx, stat ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    isClickable = true
                    isFocusable = true
                    setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
                    setOnClickListener {
                        showTransactionsDialog(stat.name, stat.transactions)
                    }
                }

                val top = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val tvRank = TextView(this).apply {
                    text = "${idx + 1}."
                    textSize = 12.5f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
                    layoutParams = LinearLayout.LayoutParams(
                        (24 * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                val tvName = TextView(this).apply {
                    text = stat.name
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val tvSum = TextView(this).apply {
                    text = formatMoney(stat.sum)
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red))
                }
                top.addView(tvRank)
                top.addView(tvName)
                top.addView(tvSum)

                val tvMeta = TextView(this).apply {
                    text = String.format(
                        Locale.US,
                        "%s • %d оп. • %.1f%% • сер. %s • макс %s",
                        stat.topCategory,
                        stat.count,
                        stat.sharePercent,
                        formatMoney(stat.avg),
                        formatMoney(stat.max)
                    )
                    textSize = 11.5f
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
                    setPadding((24 * density).toInt(), (2 * density).toInt(), 0, 0)
                }

                row.addView(top)
                row.addView(tvMeta)
                layoutMerchantList.addView(row)

                if (idx < top15.lastIndex) {
                    layoutMerchantList.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, 1
                        )
                        setBackgroundColor(dividerColor)
                    })
                }
            }
        }

        // Швидкі чіпи для пошуку за словом
        val topChips = StatisticsAnalyticsHelper.getTopKeywordChips(expenses, 8)
        layoutQuickKeywordChips.removeAllViews()
        val chipBg = ContextCompat.getColor(this, R.color.chip_background)
        val chipStroke = ContextCompat.getColor(this, R.color.chip_stroke)
        topChips.forEach { word ->
            val chip = TextView(this).apply {
                text = "#$word"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
                setPadding(
                    (12 * density).toInt(), (6 * density).toInt(),
                    (12 * density).toInt(), (6 * density).toInt()
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (6 * density).toInt() }
                background = GradientDrawable().apply {
                    cornerRadius = 50f * density
                    setColor(chipBg)
                    setStroke((1 * density).toInt().coerceAtLeast(1), chipStroke)
                }
                setOnClickListener {
                    hasUserEditedKeyword = true
                    etKeywordLookup.setText(word)
                    etKeywordLookup.setSelection(word.length)
                    renderKeywordLookup(expenses)
                }
            }
            layoutQuickKeywordChips.addView(chip)
        }

        if (!hasUserEditedKeyword && etKeywordLookup.text.isNullOrBlank() && topChips.isNotEmpty()) {
            etKeywordLookup.setText(topChips.first())
        }
        renderKeywordLookup(expenses)
    }

    private fun renderKeywordLookup(expenses: List<Transaction>) {
        layoutKeywordResult.removeAllViews()
        val density = resources.displayMetrics.density
        val term = etKeywordLookup.text?.toString().orEmpty()
        if (term.isBlank()) {
            layoutKeywordResult.addView(TextView(this).apply {
                text = "Введіть слово або натисніть #чіп вище"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            })
            return
        }

        val res = StatisticsAnalyticsHelper.computeKeywordLookup(expenses, term)
        if (res.count == 0) {
            layoutKeywordResult.addView(TextView(this).apply {
                text = "За запитом «${res.term}» витрат не знайдено"
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            })
            return
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (12 * density).toInt(), (10 * density).toInt(),
                (12 * density).toInt(), (10 * density).toInt()
            )
            background = GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(ContextCompat.getColor(this@StatisticsActivity, R.color.chip_background))
                setStroke(
                    (1 * density).toInt().coerceAtLeast(1),
                    ContextCompat.getColor(this@StatisticsActivity, R.color.chip_stroke)
                )
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "«${res.term}»: -${formatMoney(res.sum)} (${res.count} чек.)"
            textSize = 13.5f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(this).apply {
            text = "Усі чеки →"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
            setOnClickListener {
                showTransactionsDialog("Пошук: «${res.term}»", res.matches)
            }
        })
        box.addView(header)

        box.addView(TextView(this).apply {
            text = "Сер.: ${formatMoney(res.avg)} • Мін: ${formatMoney(res.min)} • Макс: ${formatMoney(res.max)}"
            textSize = 11.5f
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
            setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
        })

        val recentText = res.matches.take(3).joinToString("\n") { tx ->
            val lbl = tx.comment.ifBlank { tx.category }
            "• ${formatShortDate(tx.date)}: $lbl (${formatMoney(tx.amount)})"
        }
        box.addView(TextView(this).apply {
            text = recentText
            textSize = 11.5f
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            setLineSpacing(2f, 1f)
        })

        layoutKeywordResult.addView(box)
    }

    private fun buildTimePatternCharts(transactions: List<Transaction>) {
        val data = StatisticsAnalyticsHelper.computeTimePatterns(transactions, openingBalanceTx)

        // Дні тижня (Пн..Нд)
        val incEntries = ArrayList<BarEntry>()
        val expEntries = ArrayList<BarEntry>()
        for (i in 0..6) {
            incEntries.add(BarEntry(i.toFloat(), data.dowIncome[i].toFloat()))
            expEntries.add(BarEntry(i.toFloat(), data.dowExpense[i].toFloat()))
        }

        val incSet = BarDataSet(incEntries, "Дохід").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green)
            setDrawValues(false)
        }
        val expSet = BarDataSet(expEntries, "Витрата").apply {
            color = ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red)
            setDrawValues(false)
        }

        val barWidth = 0.32f
        val barSpace = 0.04f
        val groupSpace = 0.28f
        weekdayChart.data = BarData(incSet, expSet).apply { this.barWidth = barWidth }
        weekdayChart.xAxis.valueFormatter =
            IndexAxisValueFormatter(StatisticsAnalyticsHelper.weekdaysShort)
        weekdayChart.xAxis.setCenterAxisLabels(true)
        weekdayChart.xAxis.labelCount = 7
        weekdayChart.xAxis.axisMinimum = 0f
        weekdayChart.xAxis.axisMaximum = 7f
        weekdayChart.groupBars(0f, groupSpace, barSpace)
        tvSelectedWeekdayInfo.text = "Натисніть на день тижня для деталей"
        weekdayChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val idx = e?.x?.toInt()?.coerceIn(0, 6) ?: return
                tvSelectedWeekdayInfo.text =
                    "${StatisticsAnalyticsHelper.weekdaysFull[idx]}: +${formatMoney(data.dowIncome[idx])} | -${formatMoney(data.dowExpense[idx])} (${data.dowExpenseCount[idx]} оп.)"
            }

            override fun onNothingSelected() {
                tvSelectedWeekdayInfo.text = "Натисніть на день тижня для деталей"
            }
        })
        weekdayChart.invalidate()
        weekdayChart.animateY(400)

        // Години доби (00:00..23:00)
        val hourLabels = Array(24) { h -> String.format(Locale.US, "%02d:00", h) }
        val hourEntries = (0..23).map { h -> Entry(h.toFloat(), data.hourExpense[h].toFloat()) }
        val green = ContextCompat.getColor(this, R.color.dark_green)

        val hourSet = LineDataSet(hourEntries, "Витрати").apply {
            color = green
            lineWidth = 2.4f
            setCircleColor(green)
            circleRadius = 2.8f
            setDrawCircleHole(false)
            setDrawValues(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillColor = green
            fillAlpha = 40
        }

        hourlyChart.data = LineData(hourSet)
        hourlyChart.xAxis.valueFormatter = IndexAxisValueFormatter(hourLabels)
        hourlyChart.xAxis.labelCount = 8
        hourlyChart.xAxis.axisMinimum = 0f
        hourlyChart.xAxis.axisMaximum = 23f
        tvSelectedHourInfo.text = "Натисніть на точку графіка для деталей"
        hourlyChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val hr = e?.x?.toInt()?.coerceIn(0, 23) ?: return
                tvSelectedHourInfo.text =
                    "${hourLabels[hr]}: витрати -${formatMoney(data.hourExpense[hr])} (${data.hourExpenseCount[hr]} покупок)"
            }

            override fun onNothingSelected() {
                tvSelectedHourInfo.text = "Натисніть на точку графіка для деталей"
            }
        })
        hourlyChart.invalidate()
        hourlyChart.animateX(400)
    }

    private fun buildYearlyBarChart(transactions: List<Transaction>, year: Int) {
        val yearlyTransactions = transactions.filter {
            StatisticsAnalyticsHelper.toLocalDate(it.date).year == year
        }

        val hasOpeningInYear = openingBalanceTx != null && yearlyTransactions.any {
            StatisticsAnalyticsHelper.isOpeningBalance(it, openingBalanceTx)
        }
        if (hasOpeningInYear) {
            tvYearlyNote.visibility = View.VISIBLE
            tvYearlyNote.text = "Стартовий запис «Баланс» не враховано у стовпчиках доходів"
        } else {
            tvYearlyNote.visibility = View.GONE
        }

        val monthNames = StatisticsAnalyticsHelper.monthsShort
        val incomeEntries = ArrayList<BarEntry>()
        val expenseEntries = ArrayList<BarEntry>()
        val monthlyTotals = ArrayList<Pair<Double, Double>>()

        for (month in 1..12) {
            val monthTxs = yearlyTransactions.filter {
                StatisticsAnalyticsHelper.toLocalDate(it.date).monthValue == month
            }
            val mIncome = monthTxs
                .filter {
                    it.type == "income" && !StatisticsAnalyticsHelper.isOpeningBalance(it, openingBalanceTx)
                }
                .sumOf { it.amount }
            val mExpense = monthTxs.filter { it.type == "expense" }.sumOf { it.amount }

            monthlyTotals.add(mIncome to mExpense)
            incomeEntries.add(BarEntry((month - 1).toFloat(), mIncome.toFloat()))
            expenseEntries.add(BarEntry((month - 1).toFloat(), mExpense.toFloat()))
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

        yearlyBarChart.data = BarData(incomeDataSet, expenseDataSet).apply {
            this.barWidth = barWidth
        }
        yearlyBarChart.xAxis.valueFormatter = IndexAxisValueFormatter(monthNames)
        yearlyBarChart.xAxis.setCenterAxisLabels(true)
        yearlyBarChart.xAxis.labelCount = 12
        yearlyBarChart.xAxis.axisMinimum = 0f
        yearlyBarChart.xAxis.axisMaximum = 12f
        yearlyBarChart.groupBars(0f, groupSpace, barSpace)

        tvSelectedMonthInfo.text = "Натисніть на місяць для перегляду сум"
        yearlyBarChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
            override fun onValueSelected(e: Entry?, h: Highlight?) {
                val monthIdx = e?.x?.toInt()?.coerceIn(0, 11) ?: return
                val (mInc, mExp) = monthlyTotals[monthIdx]
                tvSelectedMonthInfo.text =
                    "${monthNames[monthIdx]} $year:  Дохід +${formatMoney(mInc)}  |  Витрата -${formatMoney(mExp)}"
            }

            override fun onNothingSelected() {
                tvSelectedMonthInfo.text = "Натисніть на місяць для перегляду сум"
            }
        })

        yearlyBarChart.invalidate()
        yearlyBarChart.animateY(450)
    }

    private fun showSalaryHistoryDialog(periodMap: Map<String, Button>) {
        val cycles = StatisticsAnalyticsHelper.computeSalaryCycles(
            allTransactions,
            System.currentTimeMillis()
        )
        if (cycles.isEmpty()) return

        val density = resources.displayMetrics.density
        val activeSalaryId = selectedSalaryTransactionId ?: cycles.first().primaryId
        val avgSalary = cycles.sumOf { it.salaryAmount } / cycles.size
        val totalSal = cycles.sumOf { it.salaryAmount }
        val totalSpent = cycles.sumOf { it.totalSpent }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (16 * density).toInt(), (12 * density).toInt(),
                (16 * density).toInt(), (4 * density).toInt()
            )
        }

        val summaryStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (12 * density).toInt(), (8 * density).toInt(),
                (12 * density).toInt(), (8 * density).toInt()
            )
            background = roundedRect(
                ColorUtils.setAlphaComponent(
                    ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green), 24
                ),
                12f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (10 * density).toInt() }
        }
        summaryStrip.addView(TextView(this).apply {
            text = "Циклів: ${cycles.size} • Середня ЗП: ${formatMoney(avgSalary)}"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
        })
        summaryStrip.addView(TextView(this).apply {
            text = "Разом ЗП: ${formatMoney(totalSal)} • Витрачено: ${formatMoney(totalSpent)} • База: ${if (salaryCycleSalaryOnly) "тільки ЗП" else "ЗП + інші"}"
            textSize = 11.5f
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
            setPadding(0, (2 * density).toInt(), 0, 0)
        })
        root.addView(summaryStrip)

        val scrollHeight = if (cycles.size > 3) (430 * density).toInt() else LinearLayout.LayoutParams.WRAP_CONTENT
        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, scrollHeight)
            isVerticalScrollBarEnabled = false
        }
        val cardsList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scrollView.addView(cardsList)
        root.addView(scrollView)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Усі зарплатні цикли")
            .setView(root)
            .setNegativeButton("Закрити", null)
            .create()

        val dividerColor = ContextCompat.getColor(this, R.color.divider_color)
        cycles.forEachIndexed { index, cycle ->
            val basis = if (salaryCycleSalaryOnly) cycle.salaryAmount else cycle.totalBudget
            val diff = basis - cycle.totalSpent
            val spentPercent = if (basis > 0.0) (cycle.totalSpent / basis) * 100.0 else 0.0
            val isSelected = cycle.salaryTxs.any { it.id == activeSalaryId }

            val startLabel = formatShortDate(cycle.startDateMillis)
            val endLabel = if (cycle.isCurrent) "сьогодні" else formatShortDate(cycle.endDateMillis)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(
                    if (isSelected) R.drawable.bg_glossy_card_selected else R.drawable.bg_glossy_card
                )
                setPadding(
                    (14 * density).toInt(), (12 * density).toInt(),
                    (14 * density).toInt(), (12 * density).toInt()
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index < cycles.lastIndex) bottomMargin = (10 * density).toInt()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedSalaryTransactionId = cycle.primaryId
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
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(this).apply {
                text = "$startLabel  →  $endLabel"
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            })
            val commentPart = if (cycle.comment.isNotBlank()) " • ${cycle.comment}" else ""
            titleCol.addView(TextView(this).apply {
                text = "${cycle.daysSpan} дн. • сер. ${formatMoney(cycle.dailyAvg)}/день$commentPart"
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            })
            headerRow.addView(titleCol)

            val badgeText = when {
                cycle.isCurrent -> "Поточний"
                isSelected -> "Обрано"
                else -> null
            }
            if (badgeText != null) {
                headerRow.addView(TextView(this).apply {
                    text = badgeText
                    textSize = 11f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
                    setPadding(
                        (10 * density).toInt(), (4 * density).toInt(),
                        (10 * density).toInt(), (4 * density).toInt()
                    )
                    background = roundedRect(
                        ColorUtils.setAlphaComponent(
                            ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green), 32
                        ),
                        50f
                    )
                })
            }
            card.addView(headerRow)

            card.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1
                ).apply {
                    topMargin = (8 * density).toInt()
                    bottomMargin = (8 * density).toInt()
                }
                setBackgroundColor(dividerColor)
            })

            val amountsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val incCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            incCol.addView(TextView(this).apply {
                text = "Зарплата"
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            })
            incCol.addView(TextView(this).apply {
                text = "+ ${formatMoney(cycle.salaryAmount)}"
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_green))
            })
            if (cycle.extraIncome > 0.0) {
                incCol.addView(TextView(this).apply {
                    text = "+${formatMoney(cycle.extraIncome)} інше"
                    textSize = 11f
                    setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
                })
            }

            val expCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            expCol.addView(TextView(this).apply {
                text = "Витрачено (${cycle.expenseCount})"
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            })
            expCol.addView(TextView(this).apply {
                text = "- ${formatMoney(cycle.totalSpent)}"
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.dark_red))
            })
            amountsRow.addView(incCol)
            amountsRow.addView(expCol)
            card.addView(amountsRow)

            val barColor = when {
                spentPercent > 100.0 -> ContextCompat.getColor(this, R.color.dark_red)
                spentPercent >= 80.0 -> Color.parseColor("#EF6C00")
                else -> ContextCompat.getColor(this, R.color.dark_green)
            }
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (5 * density).toInt()
                ).apply { topMargin = (8 * density).toInt() }
                background = roundedRect(dividerColor, 8f)
            }
            val fill = (spentPercent / 100.0).toFloat().coerceIn(0.02f, 1f)
            track.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, fill)
                background = roundedRect(barColor, 8f)
            })
            track.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, (1f - fill).coerceAtLeast(0f)
                )
            })
            card.addView(track)

            val footerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (8 * density).toInt(), 0, 0)
            }
            footerRow.addView(TextView(this).apply {
                text = "Підсумок циклу"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val sign = if (diff >= 0.0) "+" else "-"
            footerRow.addView(TextView(this).apply {
                text = String.format(Locale.US, "%s %s (%.1f%%)", sign, formatMoney(abs(diff)), spentPercent)
                textSize = 12.5f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        this@StatisticsActivity,
                        if (diff >= 0.0) R.color.dark_green else R.color.dark_red
                    )
                )
            })
            card.addView(footerRow)

            cardsList.addView(card)
        }

        dialog.show()
    }

    private fun showTransactionsDialog(title: String, transactions: List<Transaction>) {
        if (transactions.isEmpty()) {
            Toast.makeText(this, "Немає операцій для відображення", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        var typeFilter = "all" // all | income | expense
        var sortMode = 0       // 0 = newest, 1 = oldest, 2 = biggest
        val sourceList = transactions.toList()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (16 * density).toInt(), (10 * density).toInt(),
                (16 * density).toInt(), (4 * density).toInt()
            )
        }

        val searchBox = EditText(this).apply {
            hint = "Пошук: коментар, категорія, сума..."
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            maxLines = 1
            textSize = 13.5f
            setPadding(
                (12 * density).toInt(), (8 * density).toInt(),
                (12 * density).toInt(), (8 * density).toInt()
            )
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            background = ContextCompat.getDrawable(this@StatisticsActivity, R.drawable.bg_glossy_outline)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (40 * density).toInt()
            )
        }
        root.addView(searchBox)

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (8 * density).toInt() }
        }

        val btnAll = createMiniChip("Усі")
        val btnInc = createMiniChip("Доходи")
        val btnExp = createMiniChip("Витрати")
        val btnSort = createMiniChip("Новіші ⇅")

        filterRow.addView(btnAll)
        filterRow.addView(btnInc)
        filterRow.addView(btnExp)
        filterRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        filterRow.addView(btnSort)
        root.addView(filterRow)

        val tvMeta = TextView(this).apply {
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
            setPadding(0, (8 * density).toInt(), 0, (6 * density).toInt())
        }
        root.addView(tvMeta)

        val recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@StatisticsActivity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                if (sourceList.size > 5) (380 * density).toInt() else LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val adapter = JournalAdapter()
        recyclerView.adapter = adapter
        root.addView(recyclerView)

        fun updateChipColors() {
            listOf("all" to btnAll, "income" to btnInc, "expense" to btnExp).forEach { (key, tv) ->
                val active = key == typeFilter
                val green = ContextCompat.getColor(this, R.color.dark_green)
                tv.setTextColor(
                    if (active) ContextCompat.getColor(this, R.color.white_soft)
                    else ContextCompat.getColor(this, R.color.text_secondary)
                )
                tv.background = roundedRect(
                    if (active) green else ContextCompat.getColor(this, R.color.chip_background),
                    50f
                )
            }
            btnSort.text = when (sortMode) {
                0 -> "Новіші ⇅"
                1 -> "Старіші ⇅"
                else -> "Сума ↓"
            }
        }

        fun applyFilter() {
            val q = searchBox.text?.toString()?.trim()?.lowercase(ukLocale).orEmpty()
            val filtered = sourceList.filter { tx ->
                if (typeFilter != "all" && tx.type != typeFilter) return@filter false
                if (q.isNotEmpty()) {
                    val merch = StatisticsAnalyticsHelper.extractMerchant(tx.comment).orEmpty()
                    val hay = "${tx.category} ${tx.comment} $merch ${tx.amount} ${formatDateTime(tx.date)}"
                        .lowercase(ukLocale)
                    if (!hay.contains(q)) return@filter false
                }
                true
            }
            val sorted = when (sortMode) {
                0 -> filtered.sortedByDescending { it.date }
                1 -> filtered.sortedBy { it.date }
                else -> filtered.sortedByDescending { it.amount }
            }
            val sumInc = sorted.filter {
                it.type == "income" && !StatisticsAnalyticsHelper.isOpeningBalance(it, openingBalanceTx)
            }.sumOf { it.amount }
            val sumExp = sorted.filter { it.type == "expense" }.sumOf { it.amount }
            tvMeta.text = "Операцій: ${sorted.size} • +${formatMoney(sumInc)} / -${formatMoney(sumExp)}"
            adapter.submit(sorted)
            updateChipColors()
        }

        btnAll.setOnClickListener { typeFilter = "all"; applyFilter() }
        btnInc.setOnClickListener { typeFilter = "income"; applyFilter() }
        btnExp.setOnClickListener { typeFilter = "expense"; applyFilter() }
        btnSort.setOnClickListener { sortMode = (sortMode + 1) % 3; applyFilter() }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applyFilter()
        })

        applyFilter()

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(root)
            .setNegativeButton("Закрити", null)
            .show()
    }

    private fun createMiniChip(label: String): TextView {
        val density = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(
                (10 * density).toInt(), (5 * density).toInt(),
                (10 * density).toInt(), (5 * density).toInt()
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = (6 * density).toInt() }
            background = roundedRect(
                ContextCompat.getColor(this@StatisticsActivity, R.color.chip_background), 50f
            )
            setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_secondary))
        }
    }

    private inner class JournalAdapter : RecyclerView.Adapter<JournalAdapter.VH>() {
        private var items: List<Transaction> = emptyList()

        fun submit(newItems: List<Transaction>) {
            items = newItems
            notifyDataSetChanged()
        }

        inner class VH(
            val root: LinearLayout,
            val tvTitle: TextView,
            val tvSub: TextView,
            val tvAmount: TextView
        ) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val density = resources.displayMetrics.density
            val row = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val top = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
            }
            val left = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvTitle = TextView(parent.context).apply {
                textSize = 13.5f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_primary))
            }
            val tvSub = TextView(parent.context).apply {
                textSize = 11.5f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(this@StatisticsActivity, R.color.text_muted))
            }
            val tvAmount = TextView(parent.context).apply {
                textSize = 13.5f
                setTypeface(typeface, Typeface.BOLD)
                setPadding((8 * density).toInt(), 0, 0, 0)
            }
            left.addView(tvTitle)
            left.addView(tvSub)
            top.addView(left)
            top.addView(tvAmount)
            row.addView(top)
            row.addView(View(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                setBackgroundColor(ContextCompat.getColor(this@StatisticsActivity, R.color.divider_color))
            })
            return VH(row, tvTitle, tvSub, tvAmount)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val tx = items[position]
            val isOpening = StatisticsAnalyticsHelper.isOpeningBalance(tx, openingBalanceTx)
            holder.tvTitle.text = if (isOpening) "${tx.category} • стартовий баланс" else tx.category
            val commentPart = if (tx.comment.isNotBlank()) " • ${tx.comment}" else ""
            holder.tvSub.text = "${formatDateTime(tx.date)}$commentPart"

            val sign = if (tx.type == "income") "+" else "-"
            holder.tvAmount.text = "$sign ${formatMoney(tx.amount)}"
            val amtColor = when {
                isOpening -> R.color.text_secondary
                tx.type == "income" -> R.color.dark_green
                else -> R.color.dark_red
            }
            holder.tvAmount.setTextColor(ContextCompat.getColor(this@StatisticsActivity, amtColor))
        }

        override fun getItemCount(): Int = items.size
    }

    private fun applyProgressBar(fillView: View, emptyView: View, percent: Double, color: Int) {
        val fillFraction = (percent / 100.0).toFloat().coerceIn(0.02f, 1f)
        val emptyFraction = (1f - fillFraction).coerceAtLeast(0f)

        fillView.layoutParams = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, fillFraction
        )
        fillView.background = roundedRect(color, 8f)

        (fillView.parent as? View)?.apply {
            clipToOutline = true
            background = roundedRect(
                ContextCompat.getColor(this@StatisticsActivity, R.color.divider_color), 8f
            )
        }

        emptyView.layoutParams = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, emptyFraction
        )
    }

    private fun roundedRect(color: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            cornerRadius = radiusDp * density
            setColor(color)
        }
    }

    private fun isDarkTheme(): Boolean {
        val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES
    }

    private fun formatMoney(amount: Double): String = String.format(Locale.US, "%.2f ₴", amount)

    private fun formatShortDate(millis: Long): String =
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { timeZone = kyivTz }
            .format(Date(millis))

    private fun formatDateTime(millis: Long): String =
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply { timeZone = kyivTz }
            .format(Date(millis))
}