package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EntryCategory
import com.example.model.LedgerEntry
import com.example.ui.theme.LocalCourierColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.util.CategoryBreakdownItem
import com.example.util.CourierAnalytics
import com.example.util.CourierFormatters
import com.example.util.ReportBucket
import com.example.util.ReportGranularity
import kotlin.math.max

@Composable
fun ReportsScreen(
    entries: List<LedgerEntry>,
    granularity: ReportGranularity,
    weekOffset: Int,
    onGranularityChange: (ReportGranularity) -> Unit,
    onShiftWeek: (Int) -> Unit,
) {
    val semanticColors = LocalCourierColors.current

    val buckets = remember(entries, granularity, weekOffset) {
        when (granularity) {
            ReportGranularity.DAILY -> CourierAnalytics.buildDailyBuckets(entries, weekOffset)
            ReportGranularity.WEEKLY -> CourierAnalytics.buildWeeklyBuckets(entries, weekCount = 6)
        }
    }

    val rangeStart = buckets.firstOrNull()?.startEpochMs ?: 0L
    val rangeEnd = buckets.lastOrNull()?.endEpochMs ?: 0L
    val rangeEntries = remember(entries, rangeStart, rangeEnd) {
        entries.filter { it.entryDateEpochMs in rangeStart..rangeEnd }
    }
    val rangeSummary = remember(rangeEntries) {
        CourierAnalytics.summarize(rangeEntries)
    }
    val expenseBreakdown = remember(rangeEntries) {
        CourierAnalytics.buildExpenseBreakdown(rangeEntries)
    }

    var selectedBucketIndex by remember(granularity, weekOffset, buckets) {
        val activeIdx = buckets.indexOfLast { it.income > 0.0 || it.totalExpense > 0.0 }
        mutableIntStateOf(if (activeIdx >= 0) activeIdx else (buckets.lastIndex.coerceAtLeast(0)))
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Granularity Toggle (Günlük / Haftalık)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReportGranularity.entries.forEach { option ->
                        val selected = granularity == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { onGranularityChange(option) }
                                .padding(vertical = 11.dp)
                                .testTag("report_granularity_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${option.labelTr} Rapor",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Week Navigation (only for Daily view)
            if (granularity == ReportGranularity.DAILY && buckets.isNotEmpty()) {
                item {
                    val rangeLabel = "${buckets.first().subLabel} - ${buckets.last().subLabel}"
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onShiftWeek(-1) },
                                modifier = Modifier.testTag("report_prev_week_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Önceki Hafta",
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (weekOffset == 0) "Bu Hafta" else "${kotlin.math.abs(weekOffset)} Hafta Önce",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = rangeLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = { onShiftWeek(1) },
                                enabled = weekOffset < 0,
                                modifier = Modifier.testTag("report_next_week_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Sonraki Hafta",
                                )
                            }
                        }
                    }
                }
            }

            // Net Profit Summary Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (granularity == ReportGranularity.DAILY) {
                                    "Haftalık Net Kar Özeti"
                                } else {
                                    "6 Haftalık Net Kar Özeti"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                color = if (rangeSummary.netProfit >= 0.0) {
                                    semanticColors.incomeContainer
                                } else {
                                    semanticColors.expenseContainer
                                },
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = if (rangeSummary.totalIncome > 0.0) {
                                        "Marj %${rangeSummary.profitMarginPercent.toInt()}"
                                    } else {
                                        "Veri Bekleniyor"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rangeSummary.netProfit >= 0.0) {
                                        semanticColors.onIncomeContainer
                                    } else {
                                        semanticColors.onExpenseContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = CourierFormatters.formatSignedTl(rangeSummary.netProfit),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                            color = if (rangeSummary.netProfit >= 0.0) {
                                semanticColors.income
                            } else {
                                semanticColors.expense
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("report_net_profit_text"),
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReportMiniStat(
                                label = "Gelir",
                                value = CourierFormatters.formatTl(rangeSummary.totalIncome),
                                color = semanticColors.income,
                                modifier = Modifier.weight(1f),
                            )
                            ReportMiniStat(
                                label = "Yakıt",
                                value = CourierFormatters.formatTl(rangeSummary.fuelExpense),
                                color = semanticColors.fuel,
                                modifier = Modifier.weight(1f),
                            )
                            ReportMiniStat(
                                label = "Bakım",
                                value = CourierFormatters.formatTl(rangeSummary.maintenanceExpense),
                                color = semanticColors.maintenance,
                                modifier = Modifier.weight(1f),
                            )
                            ReportMiniStat(
                                label = "Diğer",
                                value = CourierFormatters.formatTl(rangeSummary.otherExpense),
                                color = semanticColors.expense,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Visual Chart 1: Grouped Income vs Expense (Fuel/Maint/Other) + Net Profit Line
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (granularity == ReportGranularity.DAILY) {
                                "Günlük Gelir, Gider & Net Kar Grafiği"
                            } else {
                                "Haftalık Gelir, Gider & Net Kar Grafiği"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ChartLegendDot(color = semanticColors.income, label = "Gelir")
                            ChartLegendDot(color = semanticColors.fuel, label = "Yakıt")
                            ChartLegendDot(color = semanticColors.maintenance, label = "Bakım")
                            ChartLegendDot(color = semanticColors.expense, label = "Diğer")
                            ChartLegendDot(color = MaterialTheme.colorScheme.primary, label = "Net Kar")
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val hasChartData = buckets.any { it.income > 0.0 || it.totalExpense > 0.0 }
                        if (hasChartData) {
                            IncomeExpenseProfitBarChart(
                                buckets = buckets,
                                selectedIndex = selectedBucketIndex.coerceIn(0, buckets.lastIndex),
                                onSelectIndex = { selectedBucketIndex = it },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.BarChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Bu dönemde grafik verisi bulunmuyor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Visual Chart 2: Expense Category Breakdown Donut Chart
            if (expenseBreakdown.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Gider Dağılımı",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            ExpenseDonutSection(
                                items = expenseBreakdown,
                                totalExpense = rangeSummary.totalExpense,
                            )
                        }
                    }
                }
            }

            // Detailed Bucket Table Header
            item {
                Text(
                    text = if (granularity == ReportGranularity.DAILY) {
                        "Günlük Kar-Zarar Dökümü"
                    } else {
                        "Haftalık Kar-Zarar Dökümü"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            items(buckets.reversed()) { bucket ->
                BucketDetailRowCard(bucket = bucket)
            }
        }
    }
}

@Composable
private fun ReportMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IncomeExpenseProfitBarChart(
    buckets: List<ReportBucket>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlightBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    val maxVal = remember(buckets) {
        val peak = buckets.maxOfOrNull { max(it.income, it.totalExpense) } ?: 0.0
        if (peak <= 0.0) 100.0 else peak * 1.15
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp, bottom = 4.dp)
            ) {
                val width = size.width
                val height = size.height
                val slotWidth = width / buckets.size.coerceAtLeast(1)

                // Horizontal reference grid lines
                for (step in 0..3) {
                    val y = height - (height * (step / 3f))
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val netPoints = mutableListOf<Offset>()

                buckets.forEachIndexed { idx, bucket ->
                    val slotLeft = idx * slotWidth
                    val slotCenter = slotLeft + slotWidth / 2f

                    if (idx == selectedIndex) {
                        drawRoundRect(
                            color = highlightBg,
                            topLeft = Offset(slotLeft + 3.dp.toPx(), 0f),
                            size = Size(slotWidth - 6.dp.toPx(), height),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                    }

                    val barWidth = (slotWidth * 0.26f).coerceIn(8.dp.toPx(), 20.dp.toPx())
                    val barGap = 4.dp.toPx()

                    // Income Bar (left)
                    val incomeHeight = ((bucket.income / maxVal).toFloat() * height).coerceIn(0f, height)
                    if (incomeHeight > 0f) {
                        drawRoundRect(
                            color = semanticColors.income,
                            topLeft = Offset(slotCenter - barGap / 2f - barWidth, height - incomeHeight),
                            size = Size(barWidth, incomeHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }

                    // Stacked Expense Bar (right): Fuel (bottom) + Maintenance (middle) + Other (top)
                    var currentBottomY = height
                    val expenseLeft = slotCenter + barGap / 2f

                    val fuelH = ((bucket.fuelExpense / maxVal).toFloat() * height).coerceIn(0f, height)
                    if (fuelH > 0f) {
                        drawRoundRect(
                            color = semanticColors.fuel,
                            topLeft = Offset(expenseLeft, currentBottomY - fuelH),
                            size = Size(barWidth, fuelH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                        currentBottomY -= fuelH
                    }

                    val maintH = ((bucket.maintenanceExpense / maxVal).toFloat() * height).coerceIn(0f, currentBottomY)
                    if (maintH > 0f) {
                        drawRoundRect(
                            color = semanticColors.maintenance,
                            topLeft = Offset(expenseLeft, currentBottomY - maintH),
                            size = Size(barWidth, maintH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                        currentBottomY -= maintH
                    }

                    val otherH = ((bucket.otherExpense / maxVal).toFloat() * height).coerceIn(0f, currentBottomY)
                    if (otherH > 0f) {
                        drawRoundRect(
                            color = semanticColors.expense,
                            topLeft = Offset(expenseLeft, currentBottomY - otherH),
                            size = Size(barWidth, otherH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }

                    // Net Profit Line Point (clamped between 0 and maxVal for clean visual trend)
                    val netClamped = bucket.netProfit.coerceAtLeast(0.0)
                    val netY = height - ((netClamped / maxVal).toFloat() * height).coerceIn(0f, height)
                    netPoints.add(Offset(slotCenter, netY))
                }

                // Draw Net Profit Trend Line
                if (netPoints.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(netPoints.first().x, netPoints.first().y)
                        for (i in 1 until netPoints.size) {
                            lineTo(netPoints[i].x, netPoints[i].y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = primaryColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                netPoints.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = if (idx == selectedIndex) primaryColor else Color.White,
                        radius = if (idx == selectedIndex) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = if (idx == selectedIndex) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Interactive Day/Week Axis Selector Row (minimum 48dp height touch target)
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEachIndexed { idx, bucket ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelectIndex(idx) }
                        .testTag("chart_bucket_selector_$idx"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }

        // Selected Bucket Inspector Card
        val activeBucket = buckets.getOrNull(selectedIndex)
        if (activeBucket != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeBucket.label} (${activeBucket.subLabel})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Gelir ${CourierFormatters.formatTl(activeBucket.income)} • Gider ${CourierFormatters.formatTl(activeBucket.totalExpense)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = CourierFormatters.formatSignedTl(activeBucket.netProfit),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = if (activeBucket.netProfit >= 0.0) {
                            semanticColors.income
                        } else {
                            semanticColors.expense
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseDonutSection(
    items: List<CategoryBreakdownItem>,
    totalExpense: Double,
) {
    val semanticColors = LocalCourierColors.current
    val paletteForCategory: (EntryCategory) -> Color = { cat ->
        when (cat) {
            EntryCategory.FUEL -> semanticColors.fuel
            EntryCategory.MAINTENANCE -> semanticColors.maintenance
            EntryCategory.FOOD_DRINK -> semanticColors.expense
            EntryCategory.EQUIPMENT -> Slate500
            EntryCategory.PHONE_DATA -> Slate400
            EntryCategory.TAX_INSURANCE -> semanticColors.income
            else -> semanticColors.expense.copy(alpha = 0.65f)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 20.dp.toPx()
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                var startAngle = -90f
                items.forEach { item ->
                    val sweep = (item.fraction * 360f).coerceAtLeast(3f)
                    drawArc(
                        color = paletteForCategory(item.category),
                        startAngle = startAngle,
                        sweepAngle = sweep - 2f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Toplam",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CourierFormatters.formatTl(totalExpense),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(paletteForCategory(item.category))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.category.labelTr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${CourierFormatters.formatTl(item.amount)} (%${(item.fraction * 100).toInt()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BucketDetailRowCard(bucket: ReportBucket) {
    val semanticColors = LocalCourierColors.current
    val hasData = bucket.income > 0.0 || bucket.totalExpense > 0.0

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${bucket.label} • ${bucket.subLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (bucket.packageCount > 0L) {
                        Text(
                            text = "${bucket.packageCount} paket teslimatı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = if (hasData) CourierFormatters.formatSignedTl(bucket.netProfit) else "₺0",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    color = when {
                        !hasData -> MaterialTheme.colorScheme.onSurfaceVariant
                        bucket.netProfit >= 0.0 -> semanticColors.income
                        else -> semanticColors.expense
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
            if (hasData) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Gelir: ${CourierFormatters.formatTl(bucket.income)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.income,
                    )
                    Text(
                        text = "Yakıt: ${CourierFormatters.formatTl(bucket.fuelExpense)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.fuel,
                    )
                    Text(
                        text = "Bakım: ${CourierFormatters.formatTl(bucket.maintenanceExpense)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.maintenance,
                    )
                }
            }
        }
    }
}
