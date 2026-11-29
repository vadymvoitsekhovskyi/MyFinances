package com.project.course.myfinance.notifications

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.project.course.myfinance.models.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object WeeklyFinanceAnalyzer {
    private const val PREFS_NAME = "weekly_finance_prefs"
    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    private const val THREE_DAYS_MS = 3L * 24 * 60 * 60 * 1000

    fun checkAndGenerateWeeklyReport(context: Context, allTransactions: List<Transaction>) {
        if (allTransactions.isEmpty()) return

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val keyLastReport = "last_weekly_report_$uid"

        val now = System.currentTimeMillis()
        val lastReportAt = prefs.getLong(keyLastReport, 0L)

        if (lastReportAt == 0L) {
            val oldestTx = allTransactions.minOf { it.date }
            if (now - oldestTx < THREE_DAYS_MS) {
                prefs.edit().putLong(keyLastReport, now).apply()
                return
            }
        } else if (now - lastReportAt < WEEK_MS) {
            return
        }

        val currentWeekStart = now - WEEK_MS
        val prevWeekStart = now - (2 * WEEK_MS)

        val currentWeekTx = allTransactions.filter { it.date in currentWeekStart..now }
        val prevWeekTx = allTransactions.filter { it.date in prevWeekStart until currentWeekStart }

        val income7d = currentWeekTx.filter { it.type == "income" }.sumOf { it.amount }
        val expense7d = currentWeekTx.filter { it.type == "expense" }.sumOf { it.amount }
        val net7d = income7d - expense7d

        val prevIncome7d = prevWeekTx.filter { it.type == "income" }.sumOf { it.amount }
        val prevExpense7d = prevWeekTx.filter { it.type == "expense" }.sumOf { it.amount }

        val topExpenseCategory = currentWeekTx
            .filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .maxByOrNull { it.value }

        val title: String
        val lines = mutableListOf<String>()

        if (currentWeekTx.isEmpty()) {
            title = "Щотижневий нагадувач про фінанси 📅"
            lines.add("За останні 7 днів не зафіксовано жодної транзакції. Не забувайте вносити витрати та доходи для точного контролю бюджету.")
        } else {
            val incomeGrowthPct = if (prevIncome7d > 0.0) {
                ((income7d - prevIncome7d) / prevIncome7d) * 100.0
            } else {
                0.0
            }

            val expenseChangePct = if (prevExpense7d > 0.0) {
                ((expense7d - prevExpense7d) / prevExpense7d) * 100.0
            } else {
                0.0
            }

            title = when {
                expenseChangePct >= 20.0 || (expense7d > income7d && expense7d > 0.0) ->
                    "Щотижневий звіт: підвищені витрати ⚠️"
                incomeGrowthPct >= 10.0 || net7d > 0.0 ->
                    "Щотижневий звіт: фінанси зростають 📈"
                else ->
                    "Щотижневий фінансовий підсумок 📊"
            }

            when {
                prevIncome7d > 0.0 && incomeGrowthPct >= 10.0 ->
                    lines.add(
                        String.format(
                            Locale.US,
                            "Ваші доходи зросли на %.0f%% (+%.2f ₴ за тиждень).",
                            incomeGrowthPct,
                            income7d
                        )
                    )
                income7d > 0.0 ->
                    lines.add(String.format(Locale.US, "Доходи за тиждень: +%.2f ₴.", income7d))
            }

            when {
                prevExpense7d > 0.0 && expenseChangePct >= 15.0 ->
                    lines.add(
                        String.format(
                            Locale.US,
                            "У вас великі витрати: -%.2f ₴ (+%.0f%% до минулого тижня).",
                            expense7d,
                            expenseChangePct
                        )
                    )
                prevExpense7d > 0.0 && expenseChangePct <= -15.0 ->
                    lines.add(
                        String.format(
                            Locale.US,
                            "Витрати зменшились на %.0f%% (-%.2f ₴) — так тримати!",
                            abs(expenseChangePct),
                            expense7d
                        )
                    )
                expense7d > 0.0 ->
                    lines.add(String.format(Locale.US, "Витрати за тиждень: -%.2f ₴.", expense7d))
            }

            if (topExpenseCategory != null && expense7d > 0.0) {
                val share = (topExpenseCategory.value / expense7d) * 100.0
                lines.add(
                    String.format(
                        Locale.US,
                        "Найбільша категорія витрат: «%s» (%.2f ₴, %.0f%%).",
                        topExpenseCategory.key,
                        topExpenseCategory.value,
                        share
                    )
                )
            }

            if (net7d >= 0.0) {
                lines.add(String.format(Locale.US, "Підсумок тижня: профіцит +%.2f ₴.", net7d))
            } else {
                lines.add(
                    String.format(
                        Locale.US,
                        "Підсумок тижня: витрати перевищили доходи на %.2f ₴.",
                        abs(net7d)
                    )
                )
            }
        }

        val weekKey = SimpleDateFormat("yyyy-'W'ww", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Europe/Kyiv")
        }.format(Date(now))

        val added = NotificationRepository.addNotification(
            context = appContext,
            notification = AppNotification(
                type = AppNotification.TYPE_WEEKLY_FINANCE,
                title = title,
                message = lines.joinToString("\n"),
                timestamp = now,
                isRead = false,
                uniqueKey = "weekly_${uid}_$weekKey"
            )
        )

        if (added) {
            prefs.edit().putLong(keyLastReport, now).apply()
        }
    }
}