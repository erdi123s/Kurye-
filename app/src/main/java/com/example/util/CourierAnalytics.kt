package com.example.util

import com.example.model.CourierDailyStat
import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LeaderboardEntry
import com.example.model.LeaderboardSortMetric
import com.example.model.LedgerEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

enum class PeriodFilter(val labelTr: String) {
    TODAY("Bugün"),
    THIS_WEEK("Bu Hafta"),
    THIS_MONTH("Bu Ay"),
    ALL("Tümü"),
}

enum class ReportGranularity(val labelTr: String) {
    DAILY("Günlük"),
    WEEKLY("Haftalık"),
}

enum class LedgerTypeFilter(val labelTr: String) {
    ALL("Tümü"),
    INCOME("Gelir"),
    EXPENSE("Gider"),
    FUEL("Yakıt"),
    MAINTENANCE("Bakım"),
}

data class PeriodSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalPackages: Long = 0L,
    val fuelExpense: Double = 0.0,
    val maintenanceExpense: Double = 0.0,
    val otherExpense: Double = 0.0,
    val profitMarginPercent: Double = 0.0,
)

data class ReportBucket(
    val label: String,
    val subLabel: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val income: Double,
    val fuelExpense: Double,
    val maintenanceExpense: Double,
    val otherExpense: Double,
    val packageCount: Long,
) {
    val totalExpense: Double
        get() = fuelExpense + maintenanceExpense + otherExpense

    val netProfit: Double
        get() = income - totalExpense
}

data class CategoryBreakdownItem(
    val category: EntryCategory,
    val amount: Double,
    val fraction: Float,
)

data class FuelLogInsight(
    val entry: LedgerEntry,
    val kmDrivenSincePrev: Long?,
    val costPerKm: Double?,
    val litersPer100Km: Double?,
)

data class MaintenanceStatus(
    val latestOdometerKm: Long,
    val nextServiceKm: Long,
    val remainingKm: Long,
    val lastServicePart: String,
    val progressFraction: Float,
)

data class VehicleExpenseStats(
    val latestOdometerKm: Long,
    val totalFuelSpent: Double,
    val totalFuelLiters: Double,
    val totalMaintenanceSpent: Double,
    val fuelCount: Int,
    val maintenanceCount: Int,
    val avgCostPerKm: Double?,
    val avgLitersPer100Km: Double?,
    val fuelInsights: List<FuelLogInsight>,
    val maintenanceLogs: List<LedgerEntry>,
    val maintenanceStatus: MaintenanceStatus?,
)

object CourierAnalytics {

    fun startOfDayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfWeekMondayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = startOfDayMs(epochMs)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDayMs(epochMs)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun filterByPeriod(
        entries: List<LedgerEntry>,
        period: PeriodFilter,
        nowMs: Long = System.currentTimeMillis(),
    ): List<LedgerEntry> {
        if (period == PeriodFilter.ALL) return entries
        val startMs = when (period) {
            PeriodFilter.TODAY -> startOfDayMs(nowMs)
            PeriodFilter.THIS_WEEK -> startOfWeekMondayMs(nowMs)
            PeriodFilter.THIS_MONTH -> startOfMonthMs(nowMs)
            PeriodFilter.ALL -> 0L
        }
        return entries.filter { it.entryDateEpochMs >= startMs }
    }

    fun summarize(entries: List<LedgerEntry>): PeriodSummary {
        var income = 0.0
        var expense = 0.0
        var packages = 0L
        var fuel = 0.0
        var maintenance = 0.0
        var other = 0.0

        for (entry in entries) {
            when (entry.resolvedType) {
                EntryType.INCOME -> {
                    income += entry.amount
                    packages += entry.packageCount
                }
                EntryType.EXPENSE -> {
                    expense += entry.amount
                    when (entry.resolvedCategory) {
                        EntryCategory.FUEL -> fuel += entry.amount
                        EntryCategory.MAINTENANCE -> maintenance += entry.amount
                        else -> other += entry.amount
                    }
                }
            }
        }
        val net = income - expense
        val margin = if (income > 0.0) ((net / income) * 100.0) else 0.0
        return PeriodSummary(
            totalIncome = income,
            totalExpense = expense,
            netProfit = net,
            totalPackages = packages,
            fuelExpense = fuel,
            maintenanceExpense = maintenance,
            otherExpense = other,
            profitMarginPercent = margin,
        )
    }

    fun buildDailyBuckets(
        entries: List<LedgerEntry>,
        weekOffset: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
    ): List<ReportBucket> {
        val baseWeekStart = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = startOfWeekMondayMs(nowMs)
            add(Calendar.WEEK_OF_YEAR, weekOffset)
        }

        val buckets = mutableListOf<ReportBucket>()
        for (dayIdx in 0 until 7) {
            val dayStartCal = (baseWeekStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayIdx)
            }
            val dayStart = dayStartCal.timeInMillis
            val dayEnd = endOfDayMs(dayStart)

            val dayEntries = entries.filter { it.entryDateEpochMs in dayStart..dayEnd }
            val summary = summarize(dayEntries)

            buckets.add(
                ReportBucket(
                    label = CourierFormatters.formatDayOfWeekShort(dayStart),
                    subLabel = CourierFormatters.formatShortDate(dayStart),
                    startEpochMs = dayStart,
                    endEpochMs = dayEnd,
                    income = summary.totalIncome,
                    fuelExpense = summary.fuelExpense,
                    maintenanceExpense = summary.maintenanceExpense,
                    otherExpense = summary.otherExpense,
                    packageCount = summary.totalPackages,
                )
            )
        }
        return buckets
    }

    fun buildWeeklyBuckets(
        entries: List<LedgerEntry>,
        weekCount: Int = 6,
        nowMs: Long = System.currentTimeMillis(),
    ): List<ReportBucket> {
        val currentWeekStart = startOfWeekMondayMs(nowMs)
        val buckets = mutableListOf<ReportBucket>()

        for (offset in -(weekCount - 1)..0) {
            val weekStartCal = Calendar.getInstance().apply {
                timeInMillis = currentWeekStart
                add(Calendar.WEEK_OF_YEAR, offset)
            }
            val weekStart = weekStartCal.timeInMillis
            val weekEndCal = (weekStartCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 6)
            }
            val weekEnd = endOfDayMs(weekEndCal.timeInMillis)

            val weekEntries = entries.filter { it.entryDateEpochMs in weekStart..weekEnd }
            val summary = summarize(weekEntries)

            val startShort = CourierFormatters.formatShortDate(weekStart)
            val endShort = CourierFormatters.formatShortDate(weekEndCal.timeInMillis)
            val label = if (offset == 0) "Bu Hf" else "${startShort.substringBefore(" ")}.${startShort.substringAfter(" ").take(3)}"

            buckets.add(
                ReportBucket(
                    label = label,
                    subLabel = "$startShort - $endShort",
                    startEpochMs = weekStart,
                    endEpochMs = weekEnd,
                    income = summary.totalIncome,
                    fuelExpense = summary.fuelExpense,
                    maintenanceExpense = summary.maintenanceExpense,
                    otherExpense = summary.otherExpense,
                    packageCount = summary.totalPackages,
                )
            )
        }
        return buckets
    }

    fun buildExpenseBreakdown(entries: List<LedgerEntry>): List<CategoryBreakdownItem> {
        val expenses = entries.filter { it.resolvedType == EntryType.EXPENSE }
        val total = expenses.sumOf { it.amount }
        if (total <= 0.0) return emptyList()

        return expenses
            .groupBy { it.resolvedCategory }
            .map { (category, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdownItem(
                    category = category,
                    amount = sum,
                    fraction = (sum / total).toFloat().coerceIn(0f, 1f),
                )
            }
            .sortedByDescending { it.amount }
    }

    fun computeVehicleStats(entries: List<LedgerEntry>): VehicleExpenseStats {
        val fuelLogsDesc = entries
            .filter { it.resolvedCategory == EntryCategory.FUEL }
            .sortedWith(
                compareByDescending<LedgerEntry> { it.odometerKm }
                    .thenByDescending { it.entryDateEpochMs }
            )

        val maintenanceLogsDesc = entries
            .filter { it.resolvedCategory == EntryCategory.MAINTENANCE }
            .sortedWith(
                compareByDescending<LedgerEntry> { it.entryDateEpochMs }
                    .thenByDescending { it.odometerKm }
            )

        val latestOdometerKm = entries
            .filter { it.odometerKm > 0L }
            .maxOfOrNull { it.odometerKm } ?: 0L

        val totalFuelSpent = fuelLogsDesc.sumOf { it.amount }
        val totalFuelLiters = fuelLogsDesc.sumOf { it.fuelLiters }
        val totalMaintenanceSpent = maintenanceLogsDesc.sumOf { it.amount }

        // Sort fuel logs with odometerKm > 0 ascending by odometer to compute interval efficiency
        val fuelWithKmAsc = fuelLogsDesc
            .filter { it.odometerKm > 0L }
            .sortedWith(compareBy<LedgerEntry> { it.odometerKm }.thenBy { it.entryDateEpochMs })

        val intervalInsightsMap = mutableMapOf<String, FuelLogInsight>()
        for (i in fuelWithKmAsc.indices) {
            val current = fuelWithKmAsc[i]
            val prev = fuelWithKmAsc.getOrNull(i - 1)
            val deltaKm = if (prev != null && current.odometerKm > prev.odometerKm) {
                current.odometerKm - prev.odometerKm
            } else null

            val costPerKm = if (deltaKm != null && deltaKm > 0L) {
                current.amount / deltaKm.toDouble()
            } else null

            val litersPer100 = if (deltaKm != null && deltaKm > 0L && current.fuelLiters > 0.0) {
                (current.fuelLiters / deltaKm.toDouble()) * 100.0
            } else null

            intervalInsightsMap[current.id] = FuelLogInsight(
                entry = current,
                kmDrivenSincePrev = deltaKm,
                costPerKm = costPerKm,
                litersPer100Km = litersPer100,
            )
        }

        val fuelInsights = fuelLogsDesc
            .sortedByDescending { it.entryDateEpochMs }
            .map { entry ->
                intervalInsightsMap[entry.id] ?: FuelLogInsight(
                    entry = entry,
                    kmDrivenSincePrev = null,
                    costPerKm = null,
                    litersPer100Km = null,
                )
            }

        val avgCostPerKm: Double?
        val avgLitersPer100Km: Double?
        if (fuelWithKmAsc.size >= 2) {
            val minKm = fuelWithKmAsc.first().odometerKm
            val maxKm = fuelWithKmAsc.last().odometerKm
            val spanKm = maxKm - minKm
            if (spanKm > 0L) {
                val subsequentFuelEntries = fuelWithKmAsc.drop(1)
                val subsequentCost = subsequentFuelEntries.sumOf { it.amount }
                val subsequentLiters = subsequentFuelEntries.sumOf { it.fuelLiters }
                avgCostPerKm = subsequentCost / spanKm.toDouble()
                avgLitersPer100Km = if (subsequentLiters > 0.0) {
                    (subsequentLiters / spanKm.toDouble()) * 100.0
                } else null
            } else {
                avgCostPerKm = null
                avgLitersPer100Km = null
            }
        } else {
            avgCostPerKm = null
            avgLitersPer100Km = null
        }

        val latestReminderMaint = maintenanceLogsDesc.firstOrNull { it.nextServiceKm > 0L }
        val maintenanceStatus = if (latestReminderMaint != null && latestOdometerKm > 0L) {
            val startKm = latestReminderMaint.odometerKm
            val targetKm = latestReminderMaint.nextServiceKm
            val remaining = targetKm - latestOdometerKm
            val totalInterval = (targetKm - startKm).coerceAtLeast(1L)
            val progressed = (latestOdometerKm - startKm).coerceIn(0L, totalInterval)
            val fraction = (progressed.toFloat() / totalInterval.toFloat()).coerceIn(0f, 1f)
            MaintenanceStatus(
                latestOdometerKm = latestOdometerKm,
                nextServiceKm = targetKm,
                remainingKm = remaining,
                lastServicePart = latestReminderMaint.maintenancePart.ifBlank { "Periyodik Bakım" },
                progressFraction = fraction,
            )
        } else null

        return VehicleExpenseStats(
            latestOdometerKm = latestOdometerKm,
            totalFuelSpent = totalFuelSpent,
            totalFuelLiters = totalFuelLiters,
            totalMaintenanceSpent = totalMaintenanceSpent,
            fuelCount = fuelLogsDesc.size,
            maintenanceCount = maintenanceLogsDesc.size,
            avgCostPerKm = avgCostPerKm,
            avgLitersPer100Km = avgLitersPer100Km,
            fuelInsights = fuelInsights,
            maintenanceLogs = maintenanceLogsDesc,
            maintenanceStatus = maintenanceStatus,
        )
    }

    fun computeLeaderboardSnapshot(
        entries: List<LedgerEntry>,
        nowMs: Long = System.currentTimeMillis(),
    ): LeaderboardSnapshot {
        val allSummary = summarize(entries)
        val weekSummary = summarize(filterByPeriod(entries, PeriodFilter.THIS_WEEK, nowMs))
        val monthSummary = summarize(filterByPeriod(entries, PeriodFilter.THIS_MONTH, nowMs))
        return LeaderboardSnapshot(
            totalIncome = roundCurrency(allSummary.totalIncome).coerceIn(0.0, 100_000_000.0),
            weeklyIncome = roundCurrency(weekSummary.totalIncome).coerceIn(0.0, 100_000_000.0),
            monthlyIncome = roundCurrency(monthSummary.totalIncome).coerceIn(0.0, 100_000_000.0),
            totalExpense = roundCurrency(allSummary.totalExpense).coerceIn(0.0, 100_000_000.0),
            netProfit = roundCurrency(allSummary.netProfit).coerceIn(-100_000_000.0, 100_000_000.0),
            totalPackages = allSummary.totalPackages.coerceIn(0L, 1_000_000L),
        )
    }

    fun rankLeaderboard(
        entries: List<LeaderboardEntry>,
        metric: LeaderboardSortMetric,
    ): List<LeaderboardEntry> {
        return entries.sortedWith(
            compareByDescending<LeaderboardEntry> { it.metricValue(metric) }
                .thenByDescending { it.totalIncome }
                .thenByDescending { it.totalPackages }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun formatPublicDisplayName(rawName: String?, fallbackUid: String): String {
        val cleaned = rawName
            ?.substringBefore('@')
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            .orEmpty()
        if (cleaned.isBlank()) {
            val suffix = fallbackUid.take(4).uppercase().ifBlank { "01" }
            return "Kurye #$suffix"
        }
        val parts = cleaned.split(" ").filter { it.isNotBlank() }
        val masked = when {
            parts.size >= 2 -> "${parts.first()} ${parts.last().first().uppercaseChar()}."
            else -> parts.first()
        }
        return masked.take(40)
    }

    fun computeDailyStats(
        entries: List<LedgerEntry>,
        maxDays: Int = 180,
    ): List<CourierDailyStat> {
        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val incomeEntries = entries.filter {
            it.resolvedType == EntryType.INCOME && it.entryDateEpochMs > 0L
        }
        if (incomeEntries.isEmpty()) return emptyList()

        return incomeEntries
            .groupBy { entry ->
                val dayStart = startOfDayMs(entry.entryDateEpochMs).coerceAtLeast(1L)
                dayKeyFormat.format(Date(dayStart)) to dayStart
            }
            .map { (keyAndStart, dayEntries) ->
                val (dayKey, dayStart) = keyAndStart
                CourierDailyStat(
                    dayKey = dayKey,
                    dayEpochMs = dayStart,
                    income = roundCurrency(dayEntries.sumOf { it.amount }).coerceIn(0.0, 100_000_000.0),
                    packageCount = dayEntries.sumOf { it.packageCount }.coerceIn(0L, 100_000L),
                    entryCount = dayEntries.size.toLong().coerceIn(0L, 10_000L),
                )
            }
            .filter { it.income > 0.0 || it.packageCount > 0L }
            .sortedByDescending { it.dayEpochMs }
            .take(maxDays)
    }

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0
}

data class LeaderboardSnapshot(
    val totalIncome: Double = 0.0,
    val weeklyIncome: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalPackages: Long = 0L,
) {
    fun matches(entry: LeaderboardEntry): Boolean {
        return kotlin.math.abs(entry.totalIncome - totalIncome) < 0.01 &&
            kotlin.math.abs(entry.weeklyIncome - weeklyIncome) < 0.01 &&
            kotlin.math.abs(entry.monthlyIncome - monthlyIncome) < 0.01 &&
            kotlin.math.abs(entry.totalExpense - totalExpense) < 0.01 &&
            kotlin.math.abs(entry.netProfit - netProfit) < 0.01 &&
            entry.totalPackages == totalPackages
    }
}

