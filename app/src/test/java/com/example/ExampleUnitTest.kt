package com.example

import com.example.analytics.AnalyticsEngine
import com.example.model.SaleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun testProfitAndMarginCalculations() {
        val sales = listOf(
            SaleEntity(id = 1, title = "Wireless Mouse", price = 100.0, cost = 60.0, quantity = 2), // Rev 200, Cost 120, Profit 80
            SaleEntity(id = 2, title = "USB Cable", price = 50.0, cost = 25.0, quantity = 1)        // Rev 50, Cost 25, Profit 25
        )
        val report = AnalyticsEngine.generateReport(sales)

        assertEquals(250.0, report.totalRevenue, 0.001)
        assertEquals(145.0, report.totalCost, 0.001)
        assertEquals(105.0, report.netProfit, 0.001)
        assertEquals(42.0, report.overallMarginPercent, 0.001) // 105 / 250 * 100
        assertEquals(3, report.salesCount)
        assertEquals(2, report.transactionCount)
        assertEquals(125.0, report.averageTicketSize, 0.01)
        assertEquals(52.5, report.averageProfitPerSale, 0.01)
    }

    @Test
    fun testLossMarginCalculation() {
        val sales = listOf(
            SaleEntity(id = 1, title = "Clearance Item", price = 30.0, cost = 50.0, quantity = 1)
        )
        val report = AnalyticsEngine.generateReport(sales)
        assertEquals(-20.0, report.netProfit, 0.001)
        assertTrue(report.overallMarginPercent < 0)
        assertEquals(1, report.marginHealth.lossCount)
    }

    @Test
    fun testTopProfitableProductRankingAndTimeOfDayStats() {
        val morningCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
        }
        val eveningCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
        }

        val sales = listOf(
            SaleEntity(id = 1, title = "Keyboard", price = 150.0, cost = 80.0, quantity = 1, timestamp = morningCal.timeInMillis),
            SaleEntity(id = 2, title = "Mousepad", price = 20.0, cost = 5.0, quantity = 2, timestamp = eveningCal.timeInMillis)
        )
        val report = AnalyticsEngine.generateReport(sales)
        assertEquals("Keyboard", report.topProfitableProducts.first().title)
        assertEquals(70.0, report.topProfitableProducts.first().totalProfit, 0.001)
        assertEquals(4, report.timeOfDayStats.size)
        assertEquals(150.0, report.timeOfDayStats.first { it.periodLabel.startsWith("Morning") }.revenue, 0.001)
        assertEquals(40.0, report.timeOfDayStats.first { it.periodLabel.startsWith("Evening") }.revenue, 0.001)
    }

    @Test
    fun testWeeklyAndMonthlyBreakdownsAndFilters() {
        val decWeek1 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 2, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val novWeekLast = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 20, 11, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sales = listOf(
            SaleEntity(id = 1, title = "Monitor", price = 300.0, cost = 200.0, quantity = 1, timestamp = decWeek1),
            SaleEntity(id = 2, title = "Stand", price = 50.0, cost = 20.0, quantity = 2, timestamp = decWeek1),
            SaleEntity(id = 3, title = "Router", price = 120.0, cost = 70.0, quantity = 1, timestamp = novWeekLast)
        )

        val report = AnalyticsEngine.generateReport(sales)
        assertEquals(2, report.weeklyBreakdown.size)
        assertEquals(2, report.monthlyBreakdown.size)

        // December 2026 monthly total: 300 + 100 = 400 rev, 200 + 40 = 240 cost, 160 profit
        val decMonth = report.monthlyBreakdown.first { it.year == 2026 && it.month == Calendar.DECEMBER }
        assertEquals(400.0, decMonth.totalRevenue, 0.001)
        assertEquals(160.0, decMonth.netProfit, 0.001)
        assertEquals(2, decMonth.salesCount)
        assertEquals(3, decMonth.unitsSold)

        // Specific week and month checks
        assertTrue(AnalyticsEngine.isSameWeek(decWeek1, decWeek1))
        assertFalse(AnalyticsEngine.isSameWeek(novWeekLast, decWeek1))
        assertTrue(AnalyticsEngine.isSameMonth(novWeekLast, 2026, Calendar.NOVEMBER))
        assertFalse(AnalyticsEngine.isSameMonth(decWeek1, 2026, Calendar.NOVEMBER))
    }

    @Test
    fun testSaturdayStartWeekMonthFromFirstDayAndCustomRange() {
        // Dec 5, 2026 is a Saturday; Dec 4, 2026 is Friday (previous week); Dec 11, 2026 is Friday (end of Sat-Fri week)
        val fridayPrevWeek = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 4, 22, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val saturdayStart = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val sundayInsideWeek = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayEnd = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 11, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val wkStartCal = Calendar.getInstance().apply {
            timeInMillis = AnalyticsEngine.startOfWeek(sundayInsideWeek)
        }
        assertEquals(Calendar.SATURDAY, wkStartCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(5, wkStartCal.get(Calendar.DAY_OF_MONTH))

        assertTrue(AnalyticsEngine.isSameWeek(saturdayStart, sundayInsideWeek))
        assertTrue(AnalyticsEngine.isSameWeek(fridayEnd, sundayInsideWeek))
        assertFalse(AnalyticsEngine.isSameWeek(fridayPrevWeek, sundayInsideWeek))

        // Month starts strictly on 1st day of month
        val nov30Late = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 23, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec1Early = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 0, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertFalse(AnalyticsEngine.isSameMonth(nov30Late, 2026, Calendar.DECEMBER))
        assertTrue(AnalyticsEngine.isSameMonth(dec1Early, 2026, Calendar.DECEMBER))

        // Custom * day to * day range
        val nov12 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 12, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertTrue(AnalyticsEngine.isInRange(nov12, nov12, dec1Early))
        assertTrue(AnalyticsEngine.isInRange(dec1Early, nov12, dec1Early))
        assertFalse(AnalyticsEngine.isInRange(sundayInsideWeek, nov12, dec1Early))
    }
}
