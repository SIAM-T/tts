package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsEngine
import com.example.analytics.PeriodQuickTotal
import com.example.analytics.SalesAnalyticsReport
import com.example.data.AppDatabase
import com.example.data.SaleRepository
import com.example.model.SaleEntity
import com.example.security.SecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TimeFilter(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM_RANGE("From–To"),
    LAST_7_DAYS("Last 7D"),
    LAST_30_DAYS("Last 30D"),
    ALL_TIME("All Time"),
    SPECIFIC_DAY("Pick Day"),
    SPECIFIC_WEEK("Pick Week"),
    SPECIFIC_MONTH("Pick Month")
}

enum class MarginFilterTier(val label: String) {
    ALL("All Margins"),
    HIGH("High (>35%)"),
    MODERATE("Healthy (15-35%)"),
    LOW("Slim (0-15%)"),
    LOSS("Loss (<0%)")
}

enum class SortOrder(val label: String) {
    NEWEST("Newest First"),
    HIGHEST_PROFIT("Highest Profit"),
    HIGHEST_MARGIN("Highest Margin %"),
    HIGHEST_PRICE("Highest Price")
}

data class TodaySummary(
    val revenue: Double = 0.0,
    val cost: Double = 0.0,
    val profit: Double = 0.0,
    val marginPercent: Double = 0.0,
    val count: Int = 0,
    val transactionCount: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    val repository = SaleRepository(db.saleDao())
    val securityManager = SecurityManager(application)

    private val _isUnlocked = MutableStateFlow(!securityManager.isPinEnabled())
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isPinEnabled = MutableStateFlow(securityManager.isPinEnabled())
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(securityManager.isBiometricEnabled())
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _isAutoLockEnabled = MutableStateFlow(securityManager.isAutoLockEnabled())
    val isAutoLockEnabled: StateFlow<Boolean> = _isAutoLockEnabled.asStateFlow()

    private val _isHapticsEnabled = MutableStateFlow(securityManager.isHapticsEnabled())
    val isHapticsEnabled: StateFlow<Boolean> = _isHapticsEnabled.asStateFlow()

    private val _currencySymbol = MutableStateFlow(securityManager.getCurrency())
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _storeName = MutableStateFlow(securityManager.getStoreName())
    val storeName: StateFlow<String> = _storeName.asStateFlow()

    private val _dailyTargetProfit = MutableStateFlow(securityManager.getDailyTargetProfit())
    val dailyTargetProfit: StateFlow<Double> = _dailyTargetProfit.asStateFlow()

    private val _timeFilter = MutableStateFlow(TimeFilter.TODAY)
    val timeFilter: StateFlow<TimeFilter> = _timeFilter.asStateFlow()

    private val _marginFilter = MutableStateFlow(MarginFilterTier.ALL)
    val marginFilter: StateFlow<MarginFilterTier> = _marginFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedAnchorMillis = MutableStateFlow(System.currentTimeMillis())
    val selectedAnchorMillis: StateFlow<Long> = _selectedAnchorMillis.asStateFlow()

    private val _customRangeStartMillis = MutableStateFlow(
        AnalyticsEngine.startOfDay(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
        )
    )
    val customRangeStartMillis: StateFlow<Long> = _customRangeStartMillis.asStateFlow()

    private val _customRangeEndMillis = MutableStateFlow(
        AnalyticsEngine.endOfDay(System.currentTimeMillis())
    )
    val customRangeEndMillis: StateFlow<Long> = _customRangeEndMillis.asStateFlow()

    private val _snackMessage = MutableSharedFlow<String>()
    val snackMessage: SharedFlow<String> = _snackMessage.asSharedFlow()

    private var suppressNextAutoLock = false

    val allSales: StateFlow<List<SaleEntity>> = repository.allSales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTitles: StateFlow<List<String>> = repository.recentTitles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySummary: StateFlow<TodaySummary> = allSales.map { sales ->
        val todayItems = sales.filter { AnalyticsEngine.isToday(it.timestamp) }
        val rev = todayItems.sumOf { it.price * it.quantity }
        val cost = todayItems.sumOf { it.cost * it.quantity }
        val prof = rev - cost
        val margin = if (rev > 0) (prof / rev) * 100.0 else 0.0
        val unitCount = todayItems.sumOf { it.quantity }
        TodaySummary(
            revenue = rev,
            cost = cost,
            profit = prof,
            marginPercent = margin,
            count = unitCount,
            transactionCount = todayItems.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodaySummary())

    val thisWeekTotal: StateFlow<PeriodQuickTotal> = allSales.map { sales ->
        val now = System.currentTimeMillis()
        AnalyticsEngine.summarizePeriod(sales.filter { AnalyticsEngine.isSameWeek(it.timestamp, now) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodQuickTotal())

    val thisMonthTotal: StateFlow<PeriodQuickTotal> = allSales.map { sales ->
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        AnalyticsEngine.summarizePeriod(sales.filter { AnalyticsEngine.isSameMonth(it.timestamp, year, month) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodQuickTotal())

    private val customRangePair = combine(_customRangeStartMillis, _customRangeEndMillis) { s, e -> s to e }

    val periodDisplayLabel: StateFlow<String> = combine(
        _timeFilter,
        _selectedAnchorMillis,
        customRangePair
    ) { filter, anchor, range ->
        formatPeriodLabel(filter, anchor, range.first, range.second)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        formatPeriodLabel(
            TimeFilter.TODAY,
            System.currentTimeMillis(),
            _customRangeStartMillis.value,
            _customRangeEndMillis.value
        )
    )

    private data class FilterState(
        val time: TimeFilter,
        val margin: MarginFilterTier,
        val query: String,
        val anchorMillis: Long,
        val sort: SortOrder,
        val rangeStartMillis: Long,
        val rangeEndMillis: Long
    )

    private val filterBase = combine(
        _timeFilter,
        _marginFilter,
        _searchQuery,
        _selectedAnchorMillis,
        _sortOrder
    ) { time, margin, query, anchorMillis, sort ->
        FilterState(time, margin, query, anchorMillis, sort, 0L, 0L)
    }

    private val filterParams = combine(filterBase, customRangePair) { base, range ->
        base.copy(rangeStartMillis = range.first, rangeEndMillis = range.second)
    }

    val filteredSales: StateFlow<List<SaleEntity>> = combine(allSales, filterParams) { sales, filter ->
        var list = filterSalesByPeriod(
            sales = sales,
            filter = filter.time,
            anchorMillis = filter.anchorMillis,
            rangeStartMillis = filter.rangeStartMillis,
            rangeEndMillis = filter.rangeEndMillis
        )

        list = when (filter.margin) {
            MarginFilterTier.ALL -> list
            MarginFilterTier.HIGH -> list.filter { it.marginPercent >= 35.0 }
            MarginFilterTier.MODERATE -> list.filter { it.marginPercent in 15.0..34.999 }
            MarginFilterTier.LOW -> list.filter { it.marginPercent in 0.0..14.999 }
            MarginFilterTier.LOSS -> list.filter { it.marginPercent < 0.0 }
        }

        if (filter.query.isNotBlank()) {
            val q = filter.query.trim().lowercase(Locale.ROOT)
            list = list.filter {
                it.title.lowercase(Locale.ROOT).contains(q) ||
                    it.note.lowercase(Locale.ROOT).contains(q)
            }
        }

        list = when (filter.sort) {
            SortOrder.NEWEST -> list.sortedByDescending { it.timestamp }
            SortOrder.HIGHEST_PROFIT -> list.sortedByDescending { it.profit }
            SortOrder.HIGHEST_MARGIN -> list.sortedByDescending { it.marginPercent }
            SortOrder.HIGHEST_PRICE -> list.sortedByDescending { it.price * it.quantity }
        }

        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentAnalyticsReport: StateFlow<SalesAnalyticsReport> = combine(
        allSales,
        _timeFilter,
        _selectedAnchorMillis,
        customRangePair
    ) { sales, time, anchor, range ->
        val list = filterSalesByPeriod(sales, time, anchor, range.first, range.second)
        AnalyticsEngine.generateReport(list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsEngine.generateReport(emptyList()))

    private val allTimeAnalytics: StateFlow<SalesAnalyticsReport> = allSales.map { sales ->
        AnalyticsEngine.generateReport(sales)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsEngine.generateReport(emptyList()))

    val allTimeWeeklyTotals: StateFlow<List<com.example.analytics.WeeklySummary>> = allTimeAnalytics
        .map { it.weeklyBreakdown }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTimeMonthlyTotals: StateFlow<List<com.example.analytics.MonthlySummary>> = allTimeAnalytics
        .map { it.monthlyBreakdown }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun filterSalesByPeriod(
        sales: List<SaleEntity>,
        filter: TimeFilter,
        anchorMillis: Long,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): List<SaleEntity> {
        val now = System.currentTimeMillis()
        val calNow = Calendar.getInstance()
        val anchorCal = Calendar.getInstance().apply { timeInMillis = anchorMillis }

        return when (filter) {
            TimeFilter.TODAY -> sales.filter { AnalyticsEngine.isToday(it.timestamp) }
            TimeFilter.YESTERDAY -> sales.filter { AnalyticsEngine.isYesterday(it.timestamp) }
            TimeFilter.THIS_WEEK -> sales.filter { AnalyticsEngine.isSameWeek(it.timestamp, now) }
            TimeFilter.THIS_MONTH -> sales.filter {
                AnalyticsEngine.isSameMonth(
                    it.timestamp,
                    calNow.get(Calendar.YEAR),
                    calNow.get(Calendar.MONTH)
                )
            }
            TimeFilter.CUSTOM_RANGE -> sales.filter {
                AnalyticsEngine.isInRange(it.timestamp, rangeStartMillis, rangeEndMillis)
            }
            TimeFilter.LAST_7_DAYS -> sales.filter { AnalyticsEngine.isInLastDays(it.timestamp, 7) }
            TimeFilter.LAST_30_DAYS -> sales.filter { AnalyticsEngine.isInLastDays(it.timestamp, 30) }
            TimeFilter.ALL_TIME -> sales
            TimeFilter.SPECIFIC_DAY -> sales.filter { AnalyticsEngine.isSameDay(it.timestamp, anchorMillis) }
            TimeFilter.SPECIFIC_WEEK -> sales.filter { AnalyticsEngine.isSameWeek(it.timestamp, anchorMillis) }
            TimeFilter.SPECIFIC_MONTH -> sales.filter {
                AnalyticsEngine.isSameMonth(
                    it.timestamp,
                    anchorCal.get(Calendar.YEAR),
                    anchorCal.get(Calendar.MONTH)
                )
            }
        }
    }

    private fun formatPeriodLabel(
        filter: TimeFilter,
        anchorMillis: Long,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): String {
        val now = System.currentTimeMillis()
        val calNow = Calendar.getInstance()
        val anchorCal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
        val sdfDay = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US)
        return when (filter) {
            TimeFilter.TODAY -> "Today • ${SimpleDateFormat("MMM d", Locale.US).format(Date(now))}"
            TimeFilter.YESTERDAY -> {
                val y = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
                "Yesterday • ${SimpleDateFormat("MMM d", Locale.US).format(Date(y))}"
            }
            TimeFilter.THIS_WEEK -> {
                val s = AnalyticsEngine.startOfWeek(now)
                val e = AnalyticsEngine.endOfWeek(s)
                "Sat–Fri • ${AnalyticsEngine.formatWeekRangeShort(s, e)}"
            }
            TimeFilter.THIS_MONTH -> {
                val range = AnalyticsEngine.formatMonthRangeLabel(
                    calNow.get(Calendar.YEAR),
                    calNow.get(Calendar.MONTH)
                )
                "Month • $range"
            }
            TimeFilter.CUSTOM_RANGE -> AnalyticsEngine.formatWeekRangeShort(rangeStartMillis, rangeEndMillis)
            TimeFilter.LAST_7_DAYS -> "Last 7 Days"
            TimeFilter.LAST_30_DAYS -> "Last 30 Days"
            TimeFilter.ALL_TIME -> "All Recorded History"
            TimeFilter.SPECIFIC_DAY -> sdfDay.format(Date(anchorMillis))
            TimeFilter.SPECIFIC_WEEK -> {
                val s = AnalyticsEngine.startOfWeek(anchorMillis)
                val e = AnalyticsEngine.endOfWeek(s)
                "Sat–Fri • ${AnalyticsEngine.formatWeekRangeShort(s, e)}"
            }
            TimeFilter.SPECIFIC_MONTH -> AnalyticsEngine.formatMonthRangeLabel(
                anchorCal.get(Calendar.YEAR),
                anchorCal.get(Calendar.MONTH)
            )
        }
    }

    fun setTimeFilter(filter: TimeFilter) {
        if (filter == TimeFilter.SPECIFIC_DAY ||
            filter == TimeFilter.SPECIFIC_WEEK ||
            filter == TimeFilter.SPECIFIC_MONTH
        ) {
            // Keep anchor or default to today if switching from All Time
            if (_timeFilter.value != filter) {
                _selectedAnchorMillis.value = System.currentTimeMillis()
            }
        }
        _timeFilter.value = filter
    }

    fun selectSpecificDay(millis: Long) {
        _selectedAnchorMillis.value = AnalyticsEngine.startOfDay(millis)
        _timeFilter.value = TimeFilter.SPECIFIC_DAY
    }

    fun selectSpecificWeek(anchorMillis: Long) {
        _selectedAnchorMillis.value = AnalyticsEngine.startOfWeek(anchorMillis)
        _timeFilter.value = TimeFilter.SPECIFIC_WEEK
    }

    fun selectSpecificMonth(year: Int, month: Int) {
        _selectedAnchorMillis.value = AnalyticsEngine.startOfMonth(year, month)
        _timeFilter.value = TimeFilter.SPECIFIC_MONTH
    }

    fun selectCustomRange(startMillis: Long, endMillis: Long) {
        val low = minOf(startMillis, endMillis)
        val high = maxOf(startMillis, endMillis)
        _customRangeStartMillis.value = AnalyticsEngine.startOfDay(low)
        _customRangeEndMillis.value = AnalyticsEngine.endOfDay(high)
        _timeFilter.value = TimeFilter.CUSTOM_RANGE
    }

    fun stepPeriod(delta: Int) {
        val current = _timeFilter.value
        val base = when (current) {
            TimeFilter.TODAY, TimeFilter.THIS_WEEK, TimeFilter.THIS_MONTH -> System.currentTimeMillis()
            else -> _selectedAnchorMillis.value
        }
        val cal = Calendar.getInstance().apply { timeInMillis = base }
        when (current) {
            TimeFilter.TODAY, TimeFilter.YESTERDAY, TimeFilter.SPECIFIC_DAY -> {
                if (current == TimeFilter.YESTERDAY) cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.add(Calendar.DAY_OF_YEAR, delta)
                selectSpecificDay(cal.timeInMillis)
            }
            TimeFilter.THIS_WEEK, TimeFilter.SPECIFIC_WEEK, TimeFilter.LAST_7_DAYS -> {
                cal.add(Calendar.WEEK_OF_YEAR, delta)
                selectSpecificWeek(cal.timeInMillis)
            }
            TimeFilter.THIS_MONTH, TimeFilter.SPECIFIC_MONTH, TimeFilter.LAST_30_DAYS -> {
                cal.add(Calendar.MONTH, delta)
                selectSpecificMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            }
            TimeFilter.CUSTOM_RANGE -> {
                val startDay = AnalyticsEngine.startOfDay(_customRangeStartMillis.value)
                val endDay = AnalyticsEngine.startOfDay(_customRangeEndMillis.value)
                val spanDays = (((endDay - startDay) / (24L * 3600L * 1000L)) + 1).toInt().coerceAtLeast(1)
                val sCal = Calendar.getInstance().apply {
                    timeInMillis = startDay
                    add(Calendar.DAY_OF_YEAR, spanDays * delta)
                }
                val eCal = Calendar.getInstance().apply {
                    timeInMillis = endDay
                    add(Calendar.DAY_OF_YEAR, spanDays * delta)
                }
                selectCustomRange(sCal.timeInMillis, eCal.timeInMillis)
            }
            TimeFilter.ALL_TIME -> Unit
        }
    }

    fun setMarginFilter(filter: MarginFilterTier) {
        _marginFilter.value = filter
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun recordSale(title: String, price: Double, cost: Double, quantity: Int = 1, note: String = "", customTimestamp: Long? = null) {
        viewModelScope.launch {
            val finalPrice = if (price < 0) 0.0 else price
            val finalCost = if (cost < 0) 0.0 else cost
            val time = customTimestamp ?: System.currentTimeMillis()
            val cleanTitle = if (title.isBlank()) "Quick Sale" else title.trim()
            val safeQty = quantity.coerceAtLeast(1)

            val sale = SaleEntity(
                title = cleanTitle,
                price = finalPrice,
                cost = finalCost,
                profit = (finalPrice - finalCost) * safeQty,
                marginPercent = if (finalPrice > 0) ((finalPrice - finalCost) / finalPrice) * 100.0 else 0.0,
                timestamp = time,
                quantity = safeQty,
                note = note.trim()
            )
            repository.insertSale(sale)
        }
    }

    fun duplicateSale(sale: SaleEntity) {
        viewModelScope.launch {
            val newSale = sale.copy(
                id = 0,
                timestamp = System.currentTimeMillis()
            )
            repository.insertSale(newSale)
            _snackMessage.emit("Repeated '${newSale.title}'")
        }
    }

    fun updateSale(sale: SaleEntity) {
        viewModelScope.launch {
            repository.updateSale(sale)
            _snackMessage.emit("Sale updated")
        }
    }

    fun deleteSale(sale: SaleEntity) {
        viewModelScope.launch {
            repository.deleteSale(sale)
            _snackMessage.emit("Sale removed")
        }
    }

    fun clearAllSales() {
        viewModelScope.launch {
            repository.clearAll()
            _snackMessage.emit("All sales data cleared")
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            repository.seedSampleData()
            _snackMessage.emit("Sample sales across multiple weeks & months loaded!")
        }
    }

    // Reactive Settings Mutations
    fun setCurrency(symbol: String) {
        securityManager.setCurrency(symbol)
        _currencySymbol.value = securityManager.getCurrency()
        viewModelScope.launch {
            _snackMessage.emit("Currency set to ${_currencySymbol.value}")
        }
    }

    fun setStoreName(name: String) {
        securityManager.setStoreName(name)
        _storeName.value = securityManager.getStoreName()
        viewModelScope.launch {
            _snackMessage.emit("Store renamed to '${_storeName.value}'")
        }
    }

    fun setDailyTarget(target: Double) {
        securityManager.setDailyTargetProfit(target)
        _dailyTargetProfit.value = securityManager.getDailyTargetProfit()
        viewModelScope.launch {
            _snackMessage.emit("Daily goal updated to ${_currencySymbol.value}${_dailyTargetProfit.value.toInt()}")
        }
    }

    fun setAutoLockEnabled(enabled: Boolean) {
        securityManager.setAutoLockEnabled(enabled)
        _isAutoLockEnabled.value = securityManager.isAutoLockEnabled()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        securityManager.setHapticsEnabled(enabled)
        _isHapticsEnabled.value = securityManager.isHapticsEnabled()
    }

    fun suppressAutoLockOnce() {
        suppressNextAutoLock = true
    }

    fun onAppBackgrounded() {
        if (suppressNextAutoLock) {
            suppressNextAutoLock = false
            return
        }
        if (_isPinEnabled.value && _isAutoLockEnabled.value) {
            _isUnlocked.value = false
        }
    }

    // Security Unlock / Lock
    fun unlockWithPin(pin: String): Boolean {
        val success = securityManager.verifyPin(pin)
        if (success) {
            _isUnlocked.value = true
        }
        return success
    }

    fun lockApp() {
        if (_isPinEnabled.value) {
            _isUnlocked.value = false
        }
    }

    fun resetPinSecurity() {
        securityManager.removePin()
        _isPinEnabled.value = false
        _isBiometricEnabled.value = false
        _isUnlocked.value = true
        viewModelScope.launch {
            _snackMessage.emit("PIN reset. Security turned off.")
        }
    }

    fun setupNewPin(pin: String) {
        securityManager.setPin(pin)
        _isPinEnabled.value = true
        _isUnlocked.value = true
        viewModelScope.launch {
            _snackMessage.emit("4-digit PIN lock activated!")
        }
    }

    fun removePinSecurity() {
        securityManager.removePin()
        _isPinEnabled.value = false
        _isBiometricEnabled.value = false
        _isUnlocked.value = true
        viewModelScope.launch {
            _snackMessage.emit("PIN lock disabled")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        if (enabled && !securityManager.canUseBiometrics()) {
            viewModelScope.launch {
                _snackMessage.emit(securityManager.getBiometricStatusMessage())
            }
            return
        }
        securityManager.setBiometricEnabled(enabled)
        _isBiometricEnabled.value = securityManager.isBiometricEnabled()
        viewModelScope.launch {
            _snackMessage.emit(if (_isBiometricEnabled.value) "Biometric unlock enabled" else "Biometric unlock disabled")
        }
    }

    fun triggerBiometricAuth(activity: Activity, isManualTest: Boolean = false) {
        if (!isManualTest && !_isBiometricEnabled.value) return
        securityManager.triggerBiometricPrompt(
            activity = activity,
            onSuccess = {
                _isUnlocked.value = true
                viewModelScope.launch {
                    _snackMessage.emit(if (isManualTest) "Biometric verification passed!" else "Unlocked with Biometrics")
                }
            },
            onError = { err ->
                if (isManualTest || err.contains("unavailable", ignoreCase = true) || err.contains("enrolled", ignoreCase = true)) {
                    viewModelScope.launch {
                        _snackMessage.emit(err)
                    }
                }
            }
        )
    }

    // Real File-Based Streaming Exports & Imports
    fun saveExportToUri(uri: Uri, isCsv: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sales = allSales.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { os ->
                        if (isCsv) {
                            repository.exportToCsvStream(sales, os).getOrThrow()
                        } else {
                            repository.exportToJsonStream(sales, os).getOrThrow()
                        }
                    } ?: throw IllegalStateException("Could not open file destination")
                }
            }
            result.onSuccess { count ->
                val ext = if (isCsv) "CSV" else "JSON"
                _snackMessage.emit("Saved $count sales to $ext file!")
            }.onFailure { err ->
                _snackMessage.emit("Export failed: ${err.localizedMessage ?: "Write error"}")
            }
        }
    }

    fun createShareFileIntent(isCsv: Boolean, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val sales = allSales.value
            val dateStamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
            val ext = if (isCsv) "csv" else "json"
            val mimeType = if (isCsv) "text/csv" else "application/json"
            val fileName = "Hisab_Sales_$dateStamp.$ext"

            val fileResult = withContext(Dispatchers.IO) {
                runCatching {
                    val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
                    exportDir.listFiles()?.forEach { it.delete() }
                    val file = File(exportDir, fileName)
                    FileOutputStream(file).use { fos ->
                        if (isCsv) {
                            repository.exportToCsvStream(sales, fos).getOrThrow()
                        } else {
                            repository.exportToJsonStream(sales, fos).getOrThrow()
                        }
                    }
                    FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                }
            }

            fileResult.onSuccess { uri ->
                suppressAutoLockOnce()
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Hisab Store Backup ($fileName)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onIntentReady(Intent.createChooser(shareIntent, "Share $ext Backup File"))
            }.onFailure { err ->
                _snackMessage.emit("Could not create export file: ${err.localizedMessage}")
            }
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val fileName = uri.lastPathSegment ?: ""
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        repository.importFromStream(input, fileName).getOrThrow()
                    } ?: throw IllegalStateException("Could not open selected file")
                }
            }
            result.onSuccess { count ->
                if (count > 0) {
                    _snackMessage.emit("Imported $count sales from file!")
                } else {
                    _snackMessage.emit("No valid sales records found in file")
                }
            }.onFailure { err ->
                _snackMessage.emit("Import failed: ${err.localizedMessage ?: "Invalid file format"}")
            }
        }
    }

    fun importFromText(rawContent: String, isCsv: Boolean) {
        viewModelScope.launch {
            val result = if (isCsv) {
                repository.importFromCsv(rawContent)
            } else {
                repository.importFromJson(rawContent)
            }
            result.onSuccess { count ->
                _snackMessage.emit("Imported $count sales successfully")
            }.onFailure { err ->
                _snackMessage.emit("Import failed: ${err.localizedMessage ?: "Invalid syntax"}")
            }
        }
    }
}
