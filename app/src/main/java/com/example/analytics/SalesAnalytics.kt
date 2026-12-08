package com.example.analytics

import com.example.model.SaleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ProductStat(
    val title: String,
    val unitsSold: Int,
    val totalRevenue: Double,
    val totalCost: Double,
    val totalProfit: Double,
    val avgMarginPercent: Double
)

data class DailySummary(
    val dateLabel: String,
    val dateTimestamp: Long,
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val marginPercent: Double,
    val salesCount: Int
)

data class WeeklySummary(
    val weekLabel: String,
    val weekStartMillis: Long,
    val weekEndMillis: Long,
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val marginPercent: Double,
    val salesCount: Int,
    val unitsSold: Int
)

data class MonthlySummary(
    val monthLabel: String,
    val year: Int,
    val month: Int, // Calendar.JANUARY .. Calendar.DECEMBER (0..11)
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val marginPercent: Double,
    val salesCount: Int,
    val unitsSold: Int
)

data class PeriodQuickTotal(
    val revenue: Double = 0.0,
    val cost: Double = 0.0,
    val profit: Double = 0.0,
    val marginPercent: Double = 0.0,
    val unitsSold: Int = 0,
    val transactionCount: Int = 0
)

data class TimeOfDayStat(
    val periodLabel: String,
    val revenue: Double,
    val profit: Double,
    val count: Int
)

data class MarginHealthBreakdown(
    val highMarginCount: Int, // > 35%
    val moderateMarginCount: Int, // 15% - 35%
    val lowMarginCount: Int, // 0% - 15%
    val lossCount: Int // < 0%
)

data class SalesAnalyticsReport(
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val overallMarginPercent: Double,
    val markupPercent: Double,
    val salesCount: Int,
    val transactionCount: Int,
    val averageTicketSize: Double,
    val averageProfitPerSale: Double,
    val topProfitableProducts: List<ProductStat>,
    val topRevenueProducts: List<ProductStat>,
    val dailyTrend: List<DailySummary>,
    val weeklyBreakdown: List<WeeklySummary>,
    val monthlyBreakdown: List<MonthlySummary>,
    val timeOfDayStats: List<TimeOfDayStat>,
    val marginHealth: MarginHealthBreakdown,
    val highestProfitSale: SaleEntity?,
    val lowestProfitSale: SaleEntity?
)

object AnalyticsEngine {

    fun generateReport(sales: List<SaleEntity>): SalesAnalyticsReport {
        if (sales.isEmpty()) {
            return SalesAnalyticsReport(
                totalRevenue = 0.0,
                totalCost = 0.0,
                netProfit = 0.0,
                overallMarginPercent = 0.0,
                markupPercent = 0.0,
                salesCount = 0,
                transactionCount = 0,
                averageTicketSize = 0.0,
                averageProfitPerSale = 0.0,
                topProfitableProducts = emptyList(),
                topRevenueProducts = emptyList(),
                dailyTrend = emptyList(),
                weeklyBreakdown = emptyList(),
                monthlyBreakdown = emptyList(),
                timeOfDayStats = emptyList(),
                marginHealth = MarginHealthBreakdown(0, 0, 0, 0),
                highestProfitSale = null,
                lowestProfitSale = null
            )
        }

        val totalRev = sales.sumOf { it.price * it.quantity }
        val totalCost = sales.sumOf { it.cost * it.quantity }
        val netProfit = totalRev - totalCost
        val unitCount = sales.sumOf { it.quantity }
        val txCount = sales.size
        val overallMargin = if (totalRev > 0) (netProfit / totalRev) * 100.0 else 0.0
        val markup = if (totalCost > 0) (netProfit / totalCost) * 100.0 else 0.0
        val avgTicket = if (txCount > 0) totalRev / txCount else 0.0
        val avgProfit = if (txCount > 0) netProfit / txCount else 0.0

        // Margin health (counted by transaction)
        var high = 0
        var mod = 0
        var low = 0
        var loss = 0
        sales.forEach { s ->
            when {
                s.marginPercent >= 35.0 -> high++
                s.marginPercent >= 15.0 -> mod++
                s.marginPercent >= 0.0 -> low++
                else -> loss++
            }
        }

        // Product stats
        val grouped = sales.groupBy { it.title.trim().lowercase(Locale.ROOT) }
        val productStats = grouped.map { (_, items) ->
            val title = items.first().title.trim().ifBlank { "Item" }
            val units = items.sumOf { it.quantity }
            val rev = items.sumOf { it.price * it.quantity }
            val cost = items.sumOf { it.cost * it.quantity }
            val prof = rev - cost
            val margin = if (rev > 0) (prof / rev) * 100.0 else 0.0
            ProductStat(
                title = title,
                unitsSold = units,
                totalRevenue = rev,
                totalCost = cost,
                totalProfit = prof,
                avgMarginPercent = margin
            )
        }

        val topProfitable = productStats.sortedByDescending { it.totalProfit }.take(5)
        val topRevenue = productStats.sortedByDescending { it.totalRevenue }.take(5)

        // Daily trend
        val sdf = SimpleDateFormat("MMM dd", Locale.US)
        val dayGrouped = sales.groupBy { s -> startOfDay(s.timestamp) }

        val dailyTrend = dayGrouped.map { (dayMillis, daySales) ->
            val dRev = daySales.sumOf { it.price * it.quantity }
            val dCost = daySales.sumOf { it.cost * it.quantity }
            val dProf = dRev - dCost
            val dMargin = if (dRev > 0) (dProf / dRev) * 100.0 else 0.0
            DailySummary(
                dateLabel = sdf.format(Date(dayMillis)),
                dateTimestamp = dayMillis,
                totalRevenue = dRev,
                totalCost = dCost,
                netProfit = dProf,
                marginPercent = dMargin,
                salesCount = daySales.size
            )
        }.sortedBy { it.dateTimestamp }

        // Weekly breakdown (Saturday -> Friday)
        val weekGrouped = sales.groupBy { s -> startOfWeek(s.timestamp) }
        val weeklyBreakdown = weekGrouped.map { (weekStart, weekSales) ->
            val weekEnd = endOfWeek(weekStart)
            val wRev = weekSales.sumOf { it.price * it.quantity }
            val wCost = weekSales.sumOf { it.cost * it.quantity }
            val wProf = wRev - wCost
            val wMargin = if (wRev > 0) (wProf / wRev) * 100.0 else 0.0
            WeeklySummary(
                weekLabel = formatWeekRangeShort(weekStart, weekEnd),
                weekStartMillis = weekStart,
                weekEndMillis = weekEnd,
                totalRevenue = wRev,
                totalCost = wCost,
                netProfit = wProf,
                marginPercent = wMargin,
                salesCount = weekSales.size,
                unitsSold = weekSales.sumOf { it.quantity }
            )
        }.sortedByDescending { it.weekStartMillis }

        // Monthly breakdown
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
        val monthGrouped = sales.groupBy { s ->
            val cal = Calendar.getInstance().apply { timeInMillis = s.timestamp }
            cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
        }
        val monthlyBreakdown = monthGrouped.map { (yearMonth, monthSales) ->
            val (year, month) = yearMonth
            val monthStart = startOfMonth(year, month)
            val mRev = monthSales.sumOf { it.price * it.quantity }
            val mCost = monthSales.sumOf { it.cost * it.quantity }
            val mProf = mRev - mCost
            val mMargin = if (mRev > 0) (mProf / mRev) * 100.0 else 0.0
            MonthlySummary(
                monthLabel = monthFormat.format(Date(monthStart)),
                year = year,
                month = month,
                totalRevenue = mRev,
                totalCost = mCost,
                netProfit = mProf,
                marginPercent = mMargin,
                salesCount = monthSales.size,
                unitsSold = monthSales.sumOf { it.quantity }
            )
        }.sortedWith(compareByDescending<MonthlySummary> { it.year }.thenByDescending { it.month })

        // Time of day breakdown (Morning, Afternoon, Evening, Night)
        val buckets = linkedMapOf(
            "Morning (5a-12p)" to mutableListOf<SaleEntity>(),
            "Afternoon (12p-5p)" to mutableListOf<SaleEntity>(),
            "Evening (5p-9p)" to mutableListOf<SaleEntity>(),
            "Night (9p-5a)" to mutableListOf<SaleEntity>()
        )
        sales.forEach { s ->
            val hour = Calendar.getInstance().apply { timeInMillis = s.timestamp }.get(Calendar.HOUR_OF_DAY)
            val key = when (hour) {
                in 5..11 -> "Morning (5a-12p)"
                in 12..16 -> "Afternoon (12p-5p)"
                in 17..20 -> "Evening (5p-9p)"
                else -> "Night (9p-5a)"
            }
            buckets[key]?.add(s)
        }
        val timeOfDayStats = buckets.map { (label, items) ->
            val rev = items.sumOf { it.price * it.quantity }
            val prof = items.sumOf { (it.price - it.cost) * it.quantity }
            TimeOfDayStat(
                periodLabel = label,
                revenue = rev,
                profit = prof,
                count = items.size
            )
        }

        val highestSale = sales.maxByOrNull { it.profit }
        val lowestSale = sales.minByOrNull { it.profit }

        return SalesAnalyticsReport(
            totalRevenue = totalRev,
            totalCost = totalCost,
            netProfit = netProfit,
            overallMarginPercent = overallMargin,
            markupPercent = markup,
            salesCount = unitCount,
            transactionCount = txCount,
            averageTicketSize = avgTicket,
            averageProfitPerSale = avgProfit,
            topProfitableProducts = topProfitable,
            topRevenueProducts = topRevenue,
            dailyTrend = dailyTrend,
            weeklyBreakdown = weeklyBreakdown,
            monthlyBreakdown = monthlyBreakdown,
            timeOfDayStats = timeOfDayStats,
            marginHealth = MarginHealthBreakdown(high, mod, low, loss),
            highestProfitSale = highestSale,
            lowestProfitSale = lowestSale
        )
    }

    fun summarizePeriod(sales: List<SaleEntity>): PeriodQuickTotal {
        if (sales.isEmpty()) return PeriodQuickTotal()
        val rev = sales.sumOf { it.price * it.quantity }
        val cost = sales.sumOf { it.cost * it.quantity }
        val prof = rev - cost
        val margin = if (rev > 0) (prof / rev) * 100.0 else 0.0
        return PeriodQuickTotal(
            revenue = rev,
            cost = cost,
            profit = prof,
            marginPercent = margin,
            unitsSold = sales.sumOf { it.quantity },
            transactionCount = sales.size
        )
    }

    fun startOfDay(timestamp: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDay(timestamp: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    /**
     * Weeks run Saturday (00:00:00.000) through Friday (23:59:59.999).
     */
    fun startOfWeek(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.SATURDAY
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromSaturday = (dow - Calendar.SATURDAY + 7) % 7
        cal.add(Calendar.DAY_OF_YEAR, -daysFromSaturday)
        return cal.timeInMillis
    }

    fun endOfWeek(weekStartMillis: Long): Long {
        return Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.SATURDAY
            timeInMillis = startOfWeek(weekStartMillis)
            add(Calendar.DAY_OF_YEAR, 6)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    /**
     * Months strictly start on the 1st day of the month (00:00:00.000).
     */
    fun startOfMonth(year: Int, month: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfMonth(year: Int, month: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun formatWeekRangeShort(weekStartMillis: Long, weekEndMillis: Long): String {
        val startCal = Calendar.getInstance().apply { timeInMillis = weekStartMillis }
        val endCal = Calendar.getInstance().apply { timeInMillis = weekEndMillis }
        val sdfMonthDay = SimpleDateFormat("MMM d", Locale.US)
        val sdfDayYear = SimpleDateFormat("d, yyyy", Locale.US)
        val sdfMonthDayYear = SimpleDateFormat("MMM d, yyyy", Locale.US)
        return if (startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
            startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
        ) {
            "${sdfMonthDay.format(Date(weekStartMillis))} – ${sdfDayYear.format(Date(weekEndMillis))}"
        } else if (startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)) {
            "${sdfMonthDay.format(Date(weekStartMillis))} – ${sdfMonthDayYear.format(Date(weekEndMillis))}"
        } else {
            "${sdfMonthDayYear.format(Date(weekStartMillis))} – ${sdfMonthDayYear.format(Date(weekEndMillis))}"
        }
    }

    fun formatMonthRangeLabel(year: Int, month: Int): String {
        return formatWeekRangeShort(startOfMonth(year, month), endOfMonth(year, month))
    }

    fun isSameDay(timestamp: Long, anchorMillis: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = anchorMillis }
        val t = Calendar.getInstance().apply { timeInMillis = timestamp }
        return a.get(Calendar.YEAR) == t.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameWeek(timestamp: Long, anchorMillis: Long): Boolean {
        val start = startOfWeek(anchorMillis)
        val end = endOfWeek(start)
        return timestamp in start..end
    }

    fun isSameMonth(timestamp: Long, year: Int, month: Int): Boolean {
        return timestamp in startOfMonth(year, month)..endOfMonth(year, month)
    }

    fun isInRange(timestamp: Long, startMillis: Long, endMillis: Long): Boolean {
        val low = startOfDay(minOf(startMillis, endMillis))
        val high = endOfDay(maxOf(startMillis, endMillis))
        return timestamp in low..high
    }

    fun isToday(timestamp: Long): Boolean {
        return isSameDay(timestamp, System.currentTimeMillis())
    }

    fun isYesterday(timestamp: Long): Boolean {
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        return isSameDay(timestamp, yesterday)
    }

    fun isInLastDays(timestamp: Long, days: Int): Boolean {
        val limit = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -(days - 1).coerceAtLeast(0))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return timestamp >= limit
    }
}
