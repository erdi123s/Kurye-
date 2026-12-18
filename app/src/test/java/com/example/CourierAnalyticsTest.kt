package com.example

import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LeaderboardEntry
import com.example.model.LeaderboardSortMetric
import com.example.model.LedgerEntry
import com.example.util.CourierAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CourierAnalyticsTest {

    @Test
    fun summarize_calculatesNetProfitAndExpensesCorrectly() {
        val now = System.currentTimeMillis()
        val entries = listOf(
            LedgerEntry(
                id = "1",
                type = EntryType.INCOME.name,
                category = EntryCategory.PACKAGE_FEE.name,
                amount = 1500.0,
                packageCount = 30,
                entryDateEpochMs = now,
            ),
            LedgerEntry(
                id = "2",
                type = EntryType.INCOME.name,
                category = EntryCategory.TIP.name,
                amount = 200.0,
                entryDateEpochMs = now,
            ),
            LedgerEntry(
                id = "3",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.FUEL.name,
                amount = 400.0,
                odometerKm = 10400,
                fuelLiters = 9.0,
                entryDateEpochMs = now,
            ),
            LedgerEntry(
                id = "4",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.MAINTENANCE.name,
                amount = 300.0,
                odometerKm = 10450,
                nextServiceKm = 13450,
                entryDateEpochMs = now,
            ),
        )

        val summary = CourierAnalytics.summarize(entries)
        assertEquals(1700.0, summary.totalIncome, 0.01)
        assertEquals(700.0, summary.totalExpense, 0.01)
        assertEquals(1000.0, summary.netProfit, 0.01)
        assertEquals(30L, summary.totalPackages)
        assertEquals(400.0, summary.fuelExpense, 0.01)
        assertEquals(300.0, summary.maintenanceExpense, 0.01)
    }

    @Test
    fun computeVehicleStats_calculatesCostPerKmAndMaintenanceProgress() {
        val now = System.currentTimeMillis()
        val entries = listOf(
            LedgerEntry(
                id = "f1",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.FUEL.name,
                amount = 300.0,
                odometerKm = 10000,
                fuelLiters = 7.0,
                entryDateEpochMs = now - 86_400_000L,
            ),
            LedgerEntry(
                id = "f2",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.FUEL.name,
                amount = 450.0,
                odometerKm = 10300,
                fuelLiters = 10.5,
                entryDateEpochMs = now,
            ),
            LedgerEntry(
                id = "m1",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.MAINTENANCE.name,
                amount = 600.0,
                odometerKm = 10100,
                maintenancePart = "Yağ Değişimi",
                nextServiceKm = 13100,
                entryDateEpochMs = now - 43_200_000L,
            ),
        )

        val stats = CourierAnalytics.computeVehicleStats(entries)
        assertEquals(10300L, stats.latestOdometerKm)
        assertEquals(750.0, stats.totalFuelSpent, 0.01)
        assertEquals(17.5, stats.totalFuelLiters, 0.01)
        assertNotNull(stats.avgCostPerKm)
        assertEquals(1.5, stats.avgCostPerKm!!, 0.01) // 450 / 300 km
        assertNotNull(stats.avgLitersPer100Km)
        assertEquals(3.5, stats.avgLitersPer100Km!!, 0.01) // 10.5 / 300 * 100
        assertNotNull(stats.maintenanceStatus)
        assertEquals(2800L, stats.maintenanceStatus!!.remainingKm)
    }

    @Test
    fun rankLeaderboard_sortsBySelectedEarningsMetric() {
        val u1 = LeaderboardEntry(
            userId = "u1",
            displayName = "Ahmet K.",
            totalIncome = 5000.0,
            weeklyIncome = 1200.0,
            monthlyIncome = 3000.0,
            netProfit = 4100.0,
            totalPackages = 100,
        )
        val u2 = LeaderboardEntry(
            userId = "u2",
            displayName = "Mehmet Y.",
            totalIncome = 8500.0,
            weeklyIncome = 900.0,
            monthlyIncome = 4200.0,
            netProfit = 3900.0,
            totalPackages = 180,
        )

        val byTotal = CourierAnalytics.rankLeaderboard(listOf(u1, u2), LeaderboardSortMetric.TOTAL_INCOME)
        assertEquals(listOf("u2", "u1"), byTotal.map { it.userId })

        val byWeekly = CourierAnalytics.rankLeaderboard(listOf(u1, u2), LeaderboardSortMetric.WEEKLY_INCOME)
        assertEquals(listOf("u1", "u2"), byWeekly.map { it.userId })

        val byNet = CourierAnalytics.rankLeaderboard(listOf(u1, u2), LeaderboardSortMetric.NET_PROFIT)
        assertEquals(listOf("u1", "u2"), byNet.map { it.userId })
    }

    @Test
    fun formatPublicDisplayName_masksSurnameAndNeverExposesEmail() {
        assertEquals("Erdi Ş.", CourierAnalytics.formatPublicDisplayName("Erdi Şahin", "uid1234"))
        assertEquals("erdi123s", CourierAnalytics.formatPublicDisplayName("erdi123s@gmail.com", "uid1234"))
        assertEquals("Kurye #UID1", CourierAnalytics.formatPublicDisplayName("", "uid1234"))
    }

    @Test
    fun computeDailyStats_groupsIncomeByDayAndIgnoresExpenses() {
        val now = 1797508800000L // fixed noon UTC-ish timestamp
        val day1Start = CourierAnalytics.startOfDayMs(now)
        val day0Start = CourierAnalytics.startOfDayMs(now - 86_400_000L)

        val entries = listOf(
            LedgerEntry(
                id = "i1",
                type = EntryType.INCOME.name,
                category = EntryCategory.PACKAGE_FEE.name,
                amount = 1000.0,
                packageCount = 20,
                entryDateEpochMs = day1Start + 3_600_000L,
            ),
            LedgerEntry(
                id = "i2",
                type = EntryType.INCOME.name,
                category = EntryCategory.TIP.name,
                amount = 150.0,
                packageCount = 0,
                entryDateEpochMs = day1Start + 7_200_000L,
            ),
            LedgerEntry(
                id = "e1",
                type = EntryType.EXPENSE.name,
                category = EntryCategory.FUEL.name,
                amount = 400.0,
                entryDateEpochMs = day1Start + 5_000_000L,
            ),
            LedgerEntry(
                id = "i3",
                type = EntryType.INCOME.name,
                category = EntryCategory.PACKAGE_FEE.name,
                amount = 800.0,
                packageCount = 16,
                entryDateEpochMs = day0Start + 3_600_000L,
            ),
        )

        val daily = CourierAnalytics.computeDailyStats(entries)
        assertEquals(2, daily.size)
        assertEquals(1150.0, daily[0].income, 0.01)
        assertEquals(20L, daily[0].packageCount)
        assertEquals(2L, daily[0].entryCount)
        assertEquals(800.0, daily[1].income, 0.01)
        assertEquals(16L, daily[1].packageCount)
        assertEquals(1L, daily[1].entryCount)
    }
}

