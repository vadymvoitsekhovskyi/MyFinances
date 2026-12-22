package com.project.course.myfinance

import com.project.course.myfinance.models.Transaction
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max

enum class CashflowGranularity { DAY, WEEK, MONTH }

data class GlobalSalarySummary(
    val asOfMillis: Long,
    val openingTransaction: Transaction?,
    val openingAmount: Double,
    val allIncomeExOpening: Double,
    val allIncomeCount: Int,
    val allExpense: Double,
    val allExpenseCount: Int,
    val currentBalance: Double,
    val firstSalaryDateMillis: Long?,
    val salaryCount: Int,
    val salaryTotal: Double,
    val salaryAvg: Double,
    val salaryMin: Double,
    val salaryMax: Double,
    val otherIncomeSinceSalary: Double,
    val otherIncomeSinceSalaryCount: Int,
    val expensesSinceSalary: Double,
    val expensesSinceSalaryCount: Int,
    val balanceBeforeFirstSalary: Double,
    val netChangeSinceFirstSalary: Double,
    val reconciliationDiff: Double,
    val directSpent: Double,
    val netOfOtherSpent: Double
)

data class SalaryCycle(
    val startDateMillis: Long,
    val endDateMillis: Long,
    val isCurrent: Boolean,
    val salaryAmount: Double,
    val extraIncome: Double,
    val totalBudget: Double,
    val totalSpent: Double,
    val daysSpan: Int,
    val dailyAvg: Double,
    val expenseCount: Int,
    val comment: String,
    val salaryTxs: List<Transaction>
) {
    val primaryId: String get() = salaryTxs.firstOrNull()?.id ?: ""
}

data class InsightItem(
    val title: String,
    val value: String,
    val subtitle: String,
    val isPositive: Boolean? = null
)

data class CashflowBucket(
    val key: String,
    val label: String,
    val income: Double,
    val expense: Double,
    val balanceAtEnd: Double
)

data class EntityStat(
    val name: String,
    val sum: Double,
    val sharePercent: Double,
    val count: Int,
    val avg: Double,
    val max: Double,
    val topCategory: String,
    val transactions: List<Transaction>
)

data class KeywordLookupResult(
    val term: String,
    val sum: Double,
    val count: Int,
    val avg: Double,
    val min: Double,
    val max: Double,
    val matches: List<Transaction>
)

data class TimePatternsData(
    val dowExpense: DoubleArray,
    val dowIncome: DoubleArray,
    val dowExpenseCount: IntArray,
    val hourExpense: DoubleArray,
    val hourExpenseCount: IntArray
)

object StatisticsAnalyticsHelper {

    val kyivZone: ZoneId = ZoneId.of("Europe/Kyiv")
    val ukLocale: Locale = Locale.forLanguageTag("uk-UA")

    val weekdaysShort = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд")
    val weekdaysFull = arrayOf(
        "Понеділок", "Вівторок", "Середа", "Четвер",
        "Пʼятниця", "Субота", "Неділя"
    )
    val monthsShort = arrayOf(
        "Січ", "Лют", "Бер", "Кві", "Тра", "Чер",
        "Лип", "Сер", "Вер", "Жов", "Лис", "Гру"
    )

    private val openingBalanceRegex =
        Regex("^(?:початковий |стартовий )?баланс(?: на початок)?$")

    private val nonWordCleanupRegex =
        Regex("[«»\"'()\\[\\]{}.,!?;:+=/\\\\|<>@#№\$%^&*~`]+")

    private val keywordCleanupRegex =
        Regex("[«»\"'()\\[\\]{}.,!?;:+=/\\\\|<>@#№\$%^&*~`0-9]+")

    private val whitespaceRegex = Regex("\\s+")
    private val digitsOnlyRegex = Regex("^\\d+$")

    private fun wordRegex(pattern: String): Regex =
        Regex("(?<![\\p{L}\\p{N}_])$pattern(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)

    private fun subRegex(pattern: String): Regex =
        Regex(pattern, RegexOption.IGNORE_CASE)

    private data class MerchantRule(val canonical: String, val patterns: List<Regex>)

    // Правила нормалізації з MyFinances-v2.html із Unicode-безпечними межами слів
    private val knownMerchants = listOf(
        MerchantRule("АТБ", listOf(wordRegex("атб"), wordRegex("atb"))),
        MerchantRule("Сільпо", listOf(subRegex("сільпо"), subRegex("сильпо"), subRegex("silpo"))),
        MerchantRule("Rozetka", listOf(subRegex("rozetka"), subRegex("розетк"))),
        MerchantRule("Comfy", listOf(subRegex("comfy"), subRegex("комфі"))),
        MerchantRule("Аврора", listOf(subRegex("аврор"), subRegex("avrora"))),
        MerchantRule("ОККО", listOf(wordRegex("окко"), wordRegex("okko"))),
        MerchantRule("WOG", listOf(wordRegex("wog"), wordRegex("вог"))),
        MerchantRule("Фора", listOf(wordRegex("фора"), wordRegex("фору"), wordRegex("for[au]"))),
        MerchantRule("Novus", listOf(subRegex("novus"), subRegex("новус"))),
        MerchantRule("EVA", listOf(wordRegex("eva"), wordRegex("єва"))),
        MerchantRule(
            "Нова Пошта",
            listOf(
                subRegex("нова\\s*пошта"),
                subRegex("нової\\s*пошти"),
                wordRegex("нп"),
                subRegex("nova\\s*poshta")
            )
        ),
        MerchantRule("Aroma Kava", listOf(subRegex("aroma\\s*kava"), subRegex("арома\\s*кава"))),
        MerchantRule(
            "Lviv Croissants",
            listOf(subRegex("lviv\\s*croissant"), subRegex("львівські\\s*круасан"))
        ),
        MerchantRule(
            "McDonald's",
            listOf(subRegex("mcdonald"), subRegex("макдональд"), wordRegex("мак"))
        ),
        MerchantRule("Bolt", listOf(wordRegex("bolt"), wordRegex("болт"))),
        MerchantRule("Uklon", listOf(subRegex("uklon"), subRegex("уклон"))),
        MerchantRule("Подорожник", listOf(subRegex("подорожник"))),
        MerchantRule("АНЦ", listOf(wordRegex("анц"))),
        MerchantRule("Епіцентр", listOf(subRegex("епіцентр"), subRegex("epicentr"))),
        MerchantRule("Metro", listOf(wordRegex("metro"), wordRegex("метро"))),
        MerchantRule("Varus", listOf(subRegex("varus"), subRegex("варус"))),
        MerchantRule("Glovo", listOf(subRegex("glovo"), subRegex("глово"))),
        MerchantRule("KFC", listOf(wordRegex("kfc"))),
        MerchantRule("Puzata Hata", listOf(subRegex("пузата\\s*хата"), subRegex("puzata"))),
        MerchantRule("Monobank", listOf(subRegex("mono"), subRegex("моно"))),
        MerchantRule("Велмарт", listOf(subRegex("велмарт"), subRegex("velmart"))),
        MerchantRule("Хижа їжа", listOf(subRegex("хижа\\s*їжа"))),
        MerchantRule("Кулиничі", listOf(subRegex("кулинич"))),
        MerchantRule("Укрпошта", listOf(subRegex("укрпошт"))),
        MerchantRule("Сінсей", listOf(subRegex("сінсей"), subRegex("sinsay"))),
        MerchantRule("Мамакофе", listOf(subRegex("мамакофе"))),
        MerchantRule("Крякря", listOf(subRegex("крякря"))),
        MerchantRule("Кажан", listOf(subRegex("кажан"))),
        MerchantRule("Лукавиця", listOf(subRegex("лукавиц"))),
        MerchantRule("Анжіо", listOf(subRegex("анжіо"))),
        MerchantRule("ПриватБанк", listOf(subRegex("приват"), subRegex("privat")))
    )

    private val stopWords = setOf(
        "і", "й", "та", "в", "у", "на", "з", "із", "зі", "до", "від", "за", "по", "для",
        "про", "при", "без", "через", "під", "над", "між", "це", "той", "те", "ті",
        "що", "як", "де", "коли", "чи", "або", "але", "бо", "не", "ні", "так", "ще", "вже",
        "дуже", "тут", "там", "мій", "моя", "моє", "наш", "ваш", "його", "її", "їх",
        "the", "and", "for", "with", "from", "in", "on", "at", "to", "of", "a", "an", "is",
        "грн", "uah", "шт", "кг", "мл", "л", "оплата", "покупка", "чек", "переказ"
    )

    fun isBalanceComment(comment: String): Boolean {
        val clean = comment.trim().lowercase(ukLocale).replace(whitespaceRegex, " ")
        return openingBalanceRegex.matches(clean)
    }

    fun isSalaryTransaction(tx: Transaction): Boolean {
        return tx.type == "income" && tx.category.trim().lowercase(ukLocale).contains("зарплат")
    }

    fun findOpeningBalanceTransaction(allTransactions: List<Transaction>): Transaction? {
        val earliest = allTransactions.minWithOrNull(
            compareBy<Transaction> { it.date }
                .thenBy { if (it.type == "income" && isBalanceComment(it.comment)) 0 else 1 }
        ) ?: return null
        return if (earliest.type == "income" && isBalanceComment(earliest.comment)) {
            earliest
        } else {
            null
        }
    }

    fun isOpeningBalance(tx: Transaction, opening: Transaction?): Boolean {
        if (opening == null) return false
        return if (opening.id.isNotBlank() && tx.id.isNotBlank()) {
            opening.id == tx.id
        } else {
            opening === tx || (
                    opening.date == tx.date &&
                            opening.amount == tx.amount &&
                            opening.type == tx.type &&
                            opening.comment == tx.comment
                    )
        }
    }

    fun getAsOfMillis(allTransactions: List<Transaction>, nowMillis: Long): Long {
        val maxTx = allTransactions.maxOfOrNull { it.date } ?: nowMillis
        return max(nowMillis, maxTx)
    }

    fun getLedgerBalance(allTransactions: List<Transaction>, asOfMillis: Long? = null): Double {
        var sum = 0.0
        for (tx in allTransactions) {
            if (asOfMillis != null && tx.date > asOfMillis) continue
            sum += if (tx.type == "income") tx.amount else -tx.amount
        }
        return sum
    }

    fun toLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(kyivZone).toLocalDate()

    fun getCalendarDaySpan(transactions: List<Transaction>): Int {
        if (transactions.isEmpty()) return 1
        var minDate = toLocalDate(transactions.first().date)
        var maxDate = minDate
        for (tx in transactions) {
            val d = toLocalDate(tx.date)
            if (d.isBefore(minDate)) minDate = d
            if (d.isAfter(maxDate)) maxDate = d
        }
        return max(1, (maxDate.toEpochDay() - minDate.toEpochDay()).toInt() + 1)
    }

    fun extractMerchant(comment: String): String? {
        val clean = comment.trim()
        if (clean.isEmpty()) return null

        for (rule in knownMerchants) {
            if (rule.patterns.any { it.containsMatchIn(clean) }) {
                return rule.canonical
            }
        }

        val normalized = clean
            .replace(nonWordCleanupRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
        if (normalized.length < 2) return null

        val words = normalized.split(' ')
            .filter { it.length > 1 && !digitsOnlyRegex.matches(it) }
        if (words.isEmpty()) return null

        val phrase = words.take(2).joinToString(" ")
        return phrase.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(ukLocale) else it.toString()
        }
    }

    fun extractKeywords(comment: String): List<String> {
        val clean = comment.lowercase(ukLocale)
            .replace(keywordCleanupRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
        if (clean.isEmpty()) return emptyList()
        return clean.split(' ')
            .filter { it.length >= 2 && it !in stopWords }
            .distinct()
    }

    fun computeGlobalSalarySummary(
        allTransactions: List<Transaction>,
        nowMillis: Long
    ): GlobalSalarySummary {
        val asOf = getAsOfMillis(allTransactions, nowMillis)
        val valid = allTransactions.filter { it.date <= asOf }
        val opening = findOpeningBalanceTransaction(allTransactions)
        val salaries = valid.filter { isSalaryTransaction(it) }.sortedBy { it.date }
        val firstSalaryMillis = salaries.firstOrNull()?.date

        val incomeExOpening = valid.filter { it.type == "income" && !isOpeningBalance(it, opening) }
        val expenses = valid.filter { it.type == "expense" }

        val openingAmount = opening?.amount ?: 0.0
        val allIncomeSum = incomeExOpening.sumOf { it.amount }
        val allExpenseSum = expenses.sumOf { it.amount }
        val currentBalance = getLedgerBalance(allTransactions, asOf)

        val salaryTotal = salaries.sumOf { it.amount }
        val otherSinceSal = if (firstSalaryMillis != null) {
            valid.filter {
                it.type == "income" &&
                        !isSalaryTransaction(it) &&
                        !isOpeningBalance(it, opening) &&
                        it.date >= firstSalaryMillis
            }
        } else {
            emptyList()
        }
        val otherSinceSalSum = otherSinceSal.sumOf { it.amount }

        val expSinceSal = if (firstSalaryMillis != null) {
            valid.filter { it.type == "expense" && it.date >= firstSalaryMillis }
        } else {
            emptyList()
        }
        val expSinceSalSum = expSinceSal.sumOf { it.amount }

        val balanceBeforeFirstSalary = if (firstSalaryMillis != null) {
            getLedgerBalance(allTransactions, firstSalaryMillis - 1L)
        } else {
            0.0
        }

        val netChangeSinceFirst = salaryTotal + otherSinceSalSum - expSinceSalSum
        val reconciledBalance = balanceBeforeFirstSalary + netChangeSinceFirst
        val reconciliationDiff = currentBalance - reconciledBalance

        return GlobalSalarySummary(
            asOfMillis = asOf,
            openingTransaction = opening,
            openingAmount = openingAmount,
            allIncomeExOpening = allIncomeSum,
            allIncomeCount = incomeExOpening.size,
            allExpense = allExpenseSum,
            allExpenseCount = expenses.size,
            currentBalance = currentBalance,
            firstSalaryDateMillis = firstSalaryMillis,
            salaryCount = salaries.size,
            salaryTotal = salaryTotal,
            salaryAvg = if (salaries.isNotEmpty()) salaryTotal / salaries.size else 0.0,
            salaryMin = salaries.minOfOrNull { it.amount } ?: 0.0,
            salaryMax = salaries.maxOfOrNull { it.amount } ?: 0.0,
            otherIncomeSinceSalary = otherSinceSalSum,
            otherIncomeSinceSalaryCount = otherSinceSal.size,
            expensesSinceSalary = expSinceSalSum,
            expensesSinceSalaryCount = expSinceSal.size,
            balanceBeforeFirstSalary = balanceBeforeFirstSalary,
            netChangeSinceFirstSalary = netChangeSinceFirst,
            reconciliationDiff = reconciliationDiff,
            directSpent = expSinceSalSum,
            netOfOtherSpent = max(0.0, expSinceSalSum - otherSinceSalSum)
        )
    }

    // Повертає цикли від найновішого до найстарішого (групує спліти ЗП в один день)
    fun computeSalaryCycles(
        allTransactions: List<Transaction>,
        nowMillis: Long
    ): List<SalaryCycle> {
        val sortedAsc = allTransactions.sortedBy { it.date }
        val salaries = sortedAsc.filter { isSalaryTransaction(it) }
        if (salaries.isEmpty()) return emptyList()

        data class DaySalaryGroup(
            val day: LocalDate,
            val startMillis: Long,
            var amount: Double,
            val txs: MutableList<Transaction>
        )

        val groups = mutableListOf<DaySalaryGroup>()
        for (s in salaries) {
            val day = toLocalDate(s.date)
            val last = groups.lastOrNull()
            if (last != null && last.day == day) {
                last.amount += s.amount
                last.txs.add(s)
            } else {
                groups.add(DaySalaryGroup(day, s.date, s.amount, mutableListOf(s)))
            }
        }

        val asOf = getAsOfMillis(allTransactions, nowMillis)
        val result = mutableListOf<SalaryCycle>()

        for (i in groups.indices) {
            val curr = groups[i]
            val next = groups.getOrNull(i + 1)
            val endMillis = next?.let { it.startMillis - 1L } ?: asOf

            val cycleTxs = sortedAsc.filter { it.date in curr.startMillis..endMillis }
            val extraIncome = cycleTxs
                .filter { tx -> tx.type == "income" && curr.txs.none { it === tx } }
                .sumOf { it.amount }
            val expenseTxs = cycleTxs.filter { it.type == "expense" }
            val totalSpent = expenseTxs.sumOf { it.amount }

            val startDay = toLocalDate(curr.startMillis)
            val endDay = toLocalDate(minOf(endMillis, asOf))
            val daysSpan = max(1, (endDay.toEpochDay() - startDay.toEpochDay()).toInt() + 1)
            val totalBudget = curr.amount + extraIncome
            val comment = curr.txs.mapNotNull { it.comment.trim().takeIf(String::isNotEmpty) }
                .distinct()
                .joinToString(", ")

            result.add(
                SalaryCycle(
                    startDateMillis = curr.startMillis,
                    endDateMillis = endMillis,
                    isCurrent = next == null,
                    salaryAmount = curr.amount,
                    extraIncome = extraIncome,
                    totalBudget = totalBudget,
                    totalSpent = totalSpent,
                    daysSpan = daysSpan,
                    dailyAvg = totalSpent / daysSpan,
                    expenseCount = expenseTxs.size,
                    comment = comment,
                    salaryTxs = curr.txs.toList()
                )
            )
        }

        return result.reversed()
    }

    fun computeSmartInsights(
        filteredTransactions: List<Transaction>,
        allTransactions: List<Transaction>,
        opening: Transaction?,
        formatMoney: (Double) -> String,
        formatShortDate: (Long) -> String
    ): List<InsightItem> {
        val expenses = filteredTransactions.filter { it.type == "expense" }
        val incomes = filteredTransactions.filter {
            it.type == "income" && !isOpeningBalance(it, opening)
        }
        val totalExp = expenses.sumOf { it.amount }

        val topCat = expenses
            .groupBy { it.category }
            .mapValues { e -> e.value.sumOf { it.amount } }
            .maxByOrNull { it.value }

        val merchAgg = mutableMapOf<String, Pair<Double, Int>>()
        for (tx in expenses) {
            val m = extractMerchant(tx.comment) ?: continue
            val prev = merchAgg[m] ?: (0.0 to 0)
            merchAgg[m] = (prev.first + tx.amount) to (prev.second + 1)
        }
        val topSpendMerch = merchAgg.maxByOrNull { it.value.first }
        val topFreqMerch = merchAgg.maxByOrNull { it.value.second }

        val dowSum = DoubleArray(7)
        val hourSum = DoubleArray(24)
        for (tx in expenses) {
            val zdt = Instant.ofEpochMilli(tx.date).atZone(kyivZone)
            dowSum[zdt.dayOfWeek.value - 1] += tx.amount
            hourSum[zdt.hour] += tx.amount
        }
        val maxDowIdx = dowSum.indices.maxByOrNull { dowSum[it] } ?: 0
        val maxHourIdx = hourSum.indices.maxByOrNull { hourSum[it] } ?: 0

        val biggestExp = expenses.maxByOrNull { it.amount }

        val periodSalaries = incomes.filter { isSalaryTransaction(it) }
        val allSalaries = allTransactions.filter { isSalaryTransaction(it) }
        val targetIncomeList = when {
            periodSalaries.isNotEmpty() -> periodSalaries
            incomes.isNotEmpty() -> incomes
            else -> allSalaries
        }
        val biggestInc = targetIncomeList
            .sortedByDescending { it.date }
            .maxByOrNull { it.amount }
        val incTitle = when {
            periodSalaries.isNotEmpty() -> "Найбільша виплата ЗП"
            incomes.isNotEmpty() -> "Найбільше надходження"
            else -> "Найбільша ЗП (усі)"
        }

        return listOf(
            InsightItem(
                title = "Топ-категорія",
                value = topCat?.key ?: "—",
                subtitle = if (topCat != null && totalExp > 0.0) {
                    String.format(
                        Locale.US,
                        "%s (%.1f%%)",
                        formatMoney(topCat.value),
                        (topCat.value / totalExp) * 100.0
                    )
                } else "Немає витрат",
                isPositive = false
            ),
            InsightItem(
                title = "Найбільше в закладі",
                value = topSpendMerch?.key ?: "—",
                subtitle = topSpendMerch?.let {
                    "${formatMoney(it.value.first)} • ${it.value.second} оп."
                } ?: "Немає коментарів"
            ),
            InsightItem(
                title = "Найчастіше місце",
                value = topFreqMerch?.key ?: "—",
                subtitle = topFreqMerch?.let {
                    val avg = it.value.first / it.value.second
                    "${it.value.second} оп. • сер. ${formatMoney(avg)}"
                } ?: "Немає коментарів"
            ),
            InsightItem(
                title = "Пік витрат",
                value = if (expenses.isNotEmpty()) {
                    String.format(Locale.US, "%s, %02d:00", weekdaysShort[maxDowIdx], maxHourIdx)
                } else "—",
                subtitle = if (expenses.isNotEmpty()) {
                    "${weekdaysFull[maxDowIdx]} (${formatMoney(dowSum[maxDowIdx])})"
                } else "Немає витрат"
            ),
            InsightItem(
                title = "Найбільша покупка",
                value = biggestExp?.let { formatMoney(it.amount) } ?: "—",
                subtitle = biggestExp?.let {
                    val lbl = it.comment.ifBlank { it.category }
                    "$lbl • ${formatShortDate(it.date)}"
                } ?: "Немає витрат",
                isPositive = false
            ),
            InsightItem(
                title = incTitle,
                value = biggestInc?.let { formatMoney(it.amount) } ?: "—",
                subtitle = biggestInc?.let {
                    val lbl = it.comment.ifBlank { it.category }
                    "$lbl • ${formatShortDate(it.date)}"
                } ?: "Немає доходів",
                isPositive = true
            )
        )
    }

    fun computeCashflowBuckets(
        filteredTransactions: List<Transaction>,
        allTransactions: List<Transaction>,
        opening: Transaction?,
        granularity: CashflowGranularity,
        nowMillis: Long
    ): List<CashflowBucket> {
        if (filteredTransactions.isEmpty()) return emptyList()

        data class Acc(var income: Double = 0.0, var expense: Double = 0.0)

        val buckets = sortedMapOf<String, Acc>()
        val asOf = getAsOfMillis(allTransactions, nowMillis)

        for (tx in filteredTransactions) {
            val d = toLocalDate(tx.date)
            val key = when (granularity) {
                CashflowGranularity.DAY -> String.format(
                    Locale.US, "%04d-%02d-%02d", d.year, d.monthValue, d.dayOfMonth
                )
                CashflowGranularity.WEEK -> {
                    val mon = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    String.format(Locale.US, "%04d-%02d-%02d", mon.year, mon.monthValue, mon.dayOfMonth)
                }
                CashflowGranularity.MONTH -> String.format(Locale.US, "%04d-%02d", d.year, d.monthValue)
            }
            val acc = buckets.getOrPut(key) { Acc() }
            if (tx.type == "income") {
                if (!isOpeningBalance(tx, opening)) acc.income += tx.amount
            } else {
                acc.expense += tx.amount
            }
        }

        return buckets.map { (key, acc) ->
            val parts = key.split('-').map { it.toInt() }
            val label: String
            val endDate: LocalDate
            when (granularity) {
                CashflowGranularity.DAY -> {
                    label = String.format(Locale.US, "%02d.%02d", parts[2], parts[1])
                    endDate = LocalDate.of(parts[0], parts[1], parts[2])
                }
                CashflowGranularity.WEEK -> {
                    label = String.format(Locale.US, "Т.%02d.%02d", parts[2], parts[1])
                    endDate = LocalDate.of(parts[0], parts[1], parts[2]).plusDays(6)
                }
                CashflowGranularity.MONTH -> {
                    label = "${monthsShort[parts[1] - 1]} ${parts[0] % 100}"
                    val first = LocalDate.of(parts[0], parts[1], 1)
                    endDate = first.withDayOfMonth(first.lengthOfMonth())
                }
            }
            val endMillis = minOf(
                endDate.atTime(23, 59, 59, 999_000_000).atZone(kyivZone).toInstant().toEpochMilli(),
                asOf
            )
            CashflowBucket(
                key = key,
                label = label,
                income = acc.income,
                expense = acc.expense,
                balanceAtEnd = getLedgerBalance(allTransactions, endMillis)
            )
        }
    }

    fun computeEntityStats(
        expenses: List<Transaction>,
        byMerchant: Boolean
    ): List<EntityStat> {
        val totalExp = expenses.sumOf { it.amount }

        class Acc(val name: String) {
            var sum = 0.0
            var count = 0
            var max = 0.0
            val catCounts = mutableMapOf<String, Int>()
            val txs = mutableListOf<Transaction>()
        }

        val map = mutableMapOf<String, Acc>()
        for (tx in expenses) {
            val keys = if (byMerchant) {
                val m = extractMerchant(tx.comment)
                if (m != null) listOf(m) else emptyList()
            } else {
                extractKeywords(tx.comment)
            }
            for (k in keys) {
                val acc = map.getOrPut(k) { Acc(k) }
                acc.sum += tx.amount
                acc.count += 1
                if (tx.amount > acc.max) acc.max = tx.amount
                acc.catCounts[tx.category] = (acc.catCounts[tx.category] ?: 0) + 1
                acc.txs.add(tx)
            }
        }

        return map.values.map { acc ->
            val topCat = acc.catCounts.maxByOrNull { it.value }?.key ?: "Інше"
            EntityStat(
                name = acc.name,
                sum = acc.sum,
                sharePercent = if (totalExp > 0.0) (acc.sum / totalExp) * 100.0 else 0.0,
                count = acc.count,
                avg = if (acc.count > 0) acc.sum / acc.count else 0.0,
                max = acc.max,
                topCategory = topCat,
                transactions = acc.txs.sortedByDescending { it.date }
            )
        }.sortedByDescending { it.sum }
    }

    fun getTopKeywordChips(expenses: List<Transaction>, limit: Int = 8): List<String> {
        val counts = mutableMapOf<String, Int>()
        for (tx in expenses) {
            for (w in extractKeywords(tx.comment)) {
                counts[w] = (counts[w] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    fun computeKeywordLookup(expenses: List<Transaction>, rawTerm: String): KeywordLookupResult {
        val term = rawTerm.trim().lowercase(ukLocale)
        if (term.isEmpty()) {
            return KeywordLookupResult("", 0.0, 0, 0.0, 0.0, 0.0, emptyList())
        }
        val matches = expenses.filter { tx ->
            val cMatch = tx.comment.lowercase(ukLocale).contains(term)
            val mMatch = extractMerchant(tx.comment)?.lowercase(ukLocale)?.contains(term) == true
            cMatch || mMatch
        }.sortedByDescending { it.date }

        if (matches.isEmpty()) {
            return KeywordLookupResult(term, 0.0, 0, 0.0, 0.0, 0.0, emptyList())
        }
        val sum = matches.sumOf { it.amount }
        return KeywordLookupResult(
            term = term,
            sum = sum,
            count = matches.size,
            avg = sum / matches.size,
            min = matches.minOf { it.amount },
            max = matches.maxOf { it.amount },
            matches = matches
        )
    }

    fun computeTimePatterns(
        filteredTransactions: List<Transaction>,
        opening: Transaction?
    ): TimePatternsData {
        val dowExp = DoubleArray(7)
        val dowInc = DoubleArray(7)
        val dowExpCount = IntArray(7)
        val hourExp = DoubleArray(24)
        val hourExpCount = IntArray(24)

        for (tx in filteredTransactions) {
            val zdt = Instant.ofEpochMilli(tx.date).atZone(kyivZone)
            val dowIdx = zdt.dayOfWeek.value - 1
            if (tx.type == "expense") {
                dowExp[dowIdx] += tx.amount
                dowExpCount[dowIdx] += 1
                hourExp[zdt.hour] += tx.amount
                hourExpCount[zdt.hour] += 1
            } else if (!isOpeningBalance(tx, opening)) {
                dowInc[dowIdx] += tx.amount
            }
        }
        return TimePatternsData(dowExp, dowInc, dowExpCount, hourExp, hourExpCount)
    }
}