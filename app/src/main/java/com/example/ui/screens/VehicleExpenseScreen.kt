package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LedgerEntry
import com.example.ui.components.HeroAuraCard
import com.example.ui.components.ModernGlassMetricPill
import com.example.ui.components.ModernSectionHeader
import com.example.ui.components.ModernSegmentedControl
import com.example.ui.theme.Amber400
import com.example.ui.theme.Indigo300
import com.example.ui.theme.LocalCourierColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.CourierAnalytics
import com.example.util.CourierFormatters
import com.example.util.FuelLogInsight
import java.util.Locale

private enum class VehicleExpenseSegment(val labelTr: String) {
    ALL("Tümü"),
    FUEL("Yakıt"),
    MAINTENANCE("Bakım"),
}

@Composable
fun VehicleExpenseScreen(
    entries: List<LedgerEntry>,
    onAddFuel: () -> Unit,
    onAddMaintenance: () -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val stats = remember(entries) { CourierAnalytics.computeVehicleStats(entries) }
    var segment by remember { mutableStateOf(VehicleExpenseSegment.ALL) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Vehicle Odometer & Efficiency Hero Cockpit Card
            item {
                HeroAuraCard(accentGlowColor = Amber400) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                color = Amber400.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Amber400.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = "Kilometre Sayacı",
                                        tint = Amber400,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Güncel Kilometre",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.68f),
                                )
                                Text(
                                    text = if (stats.latestOdometerKm > 0L) {
                                        CourierFormatters.formatKm(stats.latestOdometerKm)
                                    } else {
                                        "Km girilmedi"
                                    },
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("latest_odometer_text"),
                                )
                            }
                        }

                        if (stats.avgCostPerKm != null) {
                            Surface(
                                color = Amber400.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Amber400.copy(alpha = 0.42f)),
                                shape = RoundedCornerShape(99.dp),
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.forLanguageTag("tr-TR"),
                                        "₺%.2f / km",
                                        stats.avgCostPerKm,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Amber400,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModernGlassMetricPill(
                            label = "Toplam Yakıt",
                            value = CourierFormatters.formatTl(stats.totalFuelSpent),
                            valueColor = Amber400,
                            sublabel = if (stats.totalFuelLiters > 0.0) {
                                "${CourierFormatters.formatLiters(stats.totalFuelLiters)} • ${stats.fuelCount} alım"
                            } else {
                                "${stats.fuelCount} alım"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ModernGlassMetricPill(
                            label = "Toplam Bakım",
                            value = CourierFormatters.formatTl(stats.totalMaintenanceSpent),
                            valueColor = Indigo300,
                            sublabel = if (stats.avgLitersPer100Km != null) {
                                String.format(
                                    Locale.forLanguageTag("tr-TR"),
                                    "Ort: %.1f L/100km",
                                    stats.avgLitersPer100Km,
                                )
                            } else {
                                "${stats.maintenanceCount} işlem"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Next Maintenance Progress Card (when set)
            val maintenanceStatus = stats.maintenanceStatus
            if (maintenanceStatus != null) {
                item {
                    val isOverdue = maintenanceStatus.remainingKm <= 0L
                    val animatedProgress by animateFloatAsState(
                        targetValue = maintenanceStatus.progressFraction,
                        animationSpec = tween(durationMillis = 450),
                        label = "maintenance_progress",
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOverdue) {
                                semanticColors.expenseContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isOverdue) {
                                semanticColors.expense.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                            },
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Sonraki Bakım (${maintenanceStatus.lastServicePart})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = (if (isOverdue) semanticColors.expense else semanticColors.maintenance)
                                        .copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(99.dp),
                                ) {
                                    Text(
                                        text = if (isOverdue) {
                                            "${CourierFormatters.formatKm(kotlin.math.abs(maintenanceStatus.remainingKm))} geçti!"
                                        } else {
                                            "${CourierFormatters.formatKm(maintenanceStatus.remainingKm)} kaldı"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = if (isOverdue) semanticColors.expense else semanticColors.maintenance,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = if (isOverdue) semanticColors.expense else semanticColors.maintenance,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Hedef: ${CourierFormatters.formatKm(maintenanceStatus.nextServiceKm)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Quick Fuel & Maintenance Log Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onAddFuel,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.fuel,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_fuel_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalGasStation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Yakıt Ekle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Button(
                        onClick = onAddMaintenance,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.maintenance,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_maintenance_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Bakım Ekle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            // Modern Segmented Filter
            item {
                ModernSegmentedControl(
                    options = VehicleExpenseSegment.entries,
                    selected = segment,
                    label = { it.labelTr },
                    tagFor = { "vehicle_segment_${it.name.lowercase()}" },
                    onSelect = { segment = it },
                )
            }

            val showFuel = segment == VehicleExpenseSegment.ALL || segment == VehicleExpenseSegment.FUEL
            val showMaint = segment == VehicleExpenseSegment.ALL || segment == VehicleExpenseSegment.MAINTENANCE

            if (showFuel && stats.fuelInsights.isNotEmpty()) {
                item {
                    ModernSectionHeader(
                        title = "Yakıt Geçmişi & Analiz",
                        badgeText = "${stats.fuelInsights.size} alım",
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(stats.fuelInsights, key = { "fuel_${it.entry.id}" }) { insight ->
                    FuelInsightCard(
                        insight = insight,
                        onClick = { onEntryClick(insight.entry) },
                    )
                }
            }

            if (showMaint && stats.maintenanceLogs.isNotEmpty()) {
                item {
                    ModernSectionHeader(
                        title = "Araç Bakım Kayıtları",
                        badgeText = "${stats.maintenanceLogs.size} işlem",
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(stats.maintenanceLogs, key = { "maint_${it.id}" }) { entry ->
                    MaintenanceLogCard(
                        entry = entry,
                        onClick = { onEntryClick(entry) },
                    )
                }
            }

            val isEmptyForSegment = when (segment) {
                VehicleExpenseSegment.ALL -> stats.fuelInsights.isEmpty() && stats.maintenanceLogs.isEmpty()
                VehicleExpenseSegment.FUEL -> stats.fuelInsights.isEmpty()
                VehicleExpenseSegment.MAINTENANCE -> stats.maintenanceLogs.isEmpty()
            }

            if (isEmptyForSegment) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = if (segment == VehicleExpenseSegment.MAINTENANCE) {
                                    Icons.Rounded.Build
                                } else {
                                    Icons.Rounded.LocalGasStation
                                },
                                contentDescription = null,
                                tint = semanticColors.fuel,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Henüz araç masrafı kaydedilmedi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Her yakıt alımını ve bakım işlemini kilometre bilgisiyle kaydederek km başına maliyetini otomatik hesapla.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleStatTile(
    title: String,
    value: String,
    subtitle: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FuelInsightCard(
    insight: FuelLogInsight,
    onClick: () -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val entry = insight.entry

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("fuel_log_card_${entry.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(semanticColors.fuelContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalGasStation,
                            contentDescription = "Yakıt",
                            tint = semanticColors.fuel,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = entry.platform.ifBlank { "Yakıt Alımı" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = CourierFormatters.formatFullDate(entry.entryDateEpochMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = CourierFormatters.formatTl(entry.amount, forceDecimals = true),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    color = semanticColors.expense,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (entry.odometerKm > 0L) {
                    BadgeChip(
                        text = CourierFormatters.formatKm(entry.odometerKm),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.fuelLiters > 0.0) {
                    BadgeChip(
                        text = CourierFormatters.formatLiters(entry.fuelLiters),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (insight.kmDrivenSincePrev != null && insight.costPerKm != null) {
                    BadgeChip(
                        text = "+${insight.kmDrivenSincePrev} km • ₺${String.format(Locale.forLanguageTag("tr-TR"), "%.2f", insight.costPerKm)}/km",
                        container = semanticColors.fuelContainer,
                        content = semanticColors.onFuelContainer,
                    )
                }
            }

            if (entry.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MaintenanceLogCard(
    entry: LedgerEntry,
    onClick: () -> Unit,
) {
    val semanticColors = LocalCourierColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("maintenance_log_card_${entry.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(semanticColors.maintenanceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Araç Bakımı",
                            tint = semanticColors.maintenance,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = entry.maintenancePart.ifBlank { "Araç Bakımı" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val subtitle = buildString {
                            append(CourierFormatters.formatFullDate(entry.entryDateEpochMs))
                            if (entry.platform.isNotBlank()) {
                                append(" • ")
                                append(entry.platform)
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = CourierFormatters.formatTl(entry.amount, forceDecimals = true),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    color = semanticColors.expense,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (entry.odometerKm > 0L) {
                    BadgeChip(
                        text = "Sayaç: ${CourierFormatters.formatKm(entry.odometerKm)}",
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.nextServiceKm > 0L) {
                    BadgeChip(
                        text = "Sonraki: ${CourierFormatters.formatKm(entry.nextServiceKm)}",
                        container = semanticColors.maintenanceContainer,
                        content = semanticColors.onMaintenanceContainer,
                    )
                }
            }

            if (entry.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BadgeChip(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
