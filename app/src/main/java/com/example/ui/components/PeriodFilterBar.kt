package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.TimeFilter
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandDark
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.RevenueSapphire
import com.example.ui.theme.RevenueSapphireBg
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Calendar

@Composable
fun PeriodFilterBar(
    timeFilter: TimeFilter,
    selectedAnchorMillis: Long,
    periodLabel: String,
    hapticsEnabled: Boolean = true,
    onTimeFilterChange: (TimeFilter) -> Unit,
    onSelectSpecificDay: (Long) -> Unit,
    onSelectSpecificWeek: (Long) -> Unit,
    onSelectSpecificMonth: (year: Int, month: Int) -> Unit,
    onStepPeriod: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMonthPicker by remember { mutableStateOf(false) }

    fun openDayPicker(forWeek: Boolean) {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedAnchorMillis }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (forWeek) {
                    onSelectSpecificWeek(picked.timeInMillis)
                } else {
                    onSelectSpecificDay(picked.timeInMillis)
                }
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Horizontal scrollable filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimeFilter.entries.forEach { filter ->
                val isSelected = timeFilter == filter
                val bgColor by animateColorAsState(
                    targetValue = when {
                        isSelected && (filter == TimeFilter.SPECIFIC_WEEK || filter == TimeFilter.SPECIFIC_MONTH || filter == TimeFilter.SPECIFIC_DAY) -> RevenueSapphire
                        isSelected -> BrandDark
                        else -> SurfaceWhite
                    },
                    animationSpec = tween(220),
                    label = "chip_bg_${filter.name}"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isSelected && (filter == TimeFilter.SPECIFIC_WEEK || filter == TimeFilter.SPECIFIC_MONTH || filter == TimeFilter.SPECIFIC_DAY) -> RevenueSapphire
                        isSelected -> BrandDark
                        else -> BorderHairline
                    },
                    animationSpec = tween(220),
                    label = "chip_border_${filter.name}"
                )
                val textColor = if (isSelected) SurfaceWhite else TextPrimary

                val chipIcon = when (filter) {
                    TimeFilter.SPECIFIC_DAY -> Icons.Default.CalendarToday
                    TimeFilter.SPECIFIC_WEEK -> Icons.Default.DateRange
                    TimeFilter.SPECIFIC_MONTH -> Icons.Default.CalendarMonth
                    else -> null
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .bounceClick {
                            performHapticTap(context, hapticsEnabled)
                            when (filter) {
                                TimeFilter.SPECIFIC_DAY -> {
                                    onTimeFilterChange(TimeFilter.SPECIFIC_DAY)
                                    openDayPicker(forWeek = false)
                                }
                                TimeFilter.SPECIFIC_WEEK -> {
                                    onTimeFilterChange(TimeFilter.SPECIFIC_WEEK)
                                    openDayPicker(forWeek = true)
                                }
                                TimeFilter.SPECIFIC_MONTH -> {
                                    onTimeFilterChange(TimeFilter.SPECIFIC_MONTH)
                                    showMonthPicker = true
                                }
                                else -> onTimeFilterChange(filter)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("period_chip_${filter.name.lowercase()}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chipIcon != null) {
                            Icon(
                                imageVector = chipIcon,
                                contentDescription = null,
                                tint = if (isSelected) SurfaceWhite else RevenueSapphire,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Interactive Period Navigator Bar (step < Prev / Tap to Pick / Next >)
        val canStep = timeFilter != TimeFilter.ALL_TIME
        AnimatedVisibility(
            visible = canStep,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceWhite,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            performHapticTap(context, hapticsEnabled)
                            onStepPeriod(-1)
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .testTag("period_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Period",
                            tint = BrandDark
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performHapticTap(context, hapticsEnabled)
                                when (timeFilter) {
                                    TimeFilter.THIS_MONTH,
                                    TimeFilter.LAST_30_DAYS,
                                    TimeFilter.SPECIFIC_MONTH -> showMonthPicker = true
                                    TimeFilter.THIS_WEEK,
                                    TimeFilter.LAST_7_DAYS,
                                    TimeFilter.SPECIFIC_WEEK -> openDayPicker(forWeek = true)
                                    else -> openDayPicker(forWeek = false)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = when (timeFilter) {
                                TimeFilter.THIS_MONTH, TimeFilter.SPECIFIC_MONTH -> Icons.Default.CalendarMonth
                                TimeFilter.THIS_WEEK, TimeFilter.SPECIFIC_WEEK -> Icons.Default.DateRange
                                else -> Icons.Default.CalendarToday
                            },
                            contentDescription = null,
                            tint = RevenueSapphire,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AnimatedContent(
                            targetState = periodLabel,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "period_label_anim"
                        ) { label ->
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            performHapticTap(context, hapticsEnabled)
                            onStepPeriod(1)
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .testTag("period_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Period",
                            tint = BrandDark
                        )
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        val anchorCal = remember(selectedAnchorMillis) {
            Calendar.getInstance().apply { timeInMillis = selectedAnchorMillis }
        }
        MonthYearPickerDialog(
            initialYear = anchorCal.get(Calendar.YEAR),
            initialMonth = anchorCal.get(Calendar.MONTH),
            onDismiss = { showMonthPicker = false },
            onConfirm = { y, m ->
                onSelectSpecificMonth(y, m)
                showMonthPicker = false
            }
        )
    }
}

@Composable
fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int) -> Unit
) {
    var selectedYear by remember { mutableIntStateOf(initialYear) }
    var selectedMonth by remember { mutableIntStateOf(initialMonth) }

    val months = listOf(
        "Jan", "Feb", "Mar", "Apr",
        "May", "Jun", "Jul", "Aug",
        "Sep", "Oct", "Nov", "Dec"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Select Month & Year",
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Year Stepper
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceSubtle)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear-- }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Year",
                            tint = BrandDark
                        )
                    }
                    Text(
                        text = "$selectedYear",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandDark,
                        style = TabularNumberStyle
                    )
                    IconButton(onClick = { selectedYear++ }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Year",
                            tint = BrandDark
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3x4 Month Grid
                for (rowIdx in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 0 until 3) {
                            val monthIdx = rowIdx * 3 + colIdx
                            val isSelected = selectedMonth == monthIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) RevenueSapphire else SurfaceSubtle)
                                    .border(
                                        1.dp,
                                        if (isSelected) RevenueSapphire else BorderHairline,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedMonth = monthIdx }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = months[monthIdx],
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else TextPrimary
                                )
                            }
                        }
                    }
                    if (rowIdx < 3) Spacer(modifier = Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedYear, selectedMonth) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandDark)
            ) {
                Text("View Month", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
