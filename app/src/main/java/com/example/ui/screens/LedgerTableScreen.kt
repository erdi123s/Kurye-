package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LedgerEntry
import com.example.ui.components.HeroAuraCard
import com.example.ui.components.HeroRatioBar
import com.example.ui.components.ModernGlassMetricPill
import com.example.ui.components.ModernSectionHeader
import com.example.ui.components.ModernSegmentedControl
import com.example.ui.theme.Coral400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.LocalCourierColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.CourierAnalytics
import com.example.util.CourierFormatters
import com.example.util.LedgerTypeFilter
import com.example.util.PeriodFilter

@Composable
fun LedgerTableScreen(
    entries: List<LedgerEntry>,
    periodFilter: PeriodFilter,
    typeFilter: LedgerTypeFilter,
    searchQuery: String,
    onPeriodFilterChange: (PeriodFilter) -> Unit,
    onTypeFilterChange: (LedgerTypeFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddQuickIncome: () -> Unit,
    onAddQuickExpense: () -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
) {
    val semanticColors = LocalCourierColors.current

    val periodEntries = remember(entries, periodFilter) {
        CourierAnalytics.filterByPeriod(entries, periodFilter)
    }
    val summary = remember(periodEntries) {
        CourierAnalytics.summarize(periodEntries)
    }

    val filteredEntries = remember(periodEntries, typeFilter, searchQuery) {
        val byType = when (typeFilter) {
            LedgerTypeFilter.ALL -> periodEntries
            LedgerTypeFilter.INCOME -> periodEntries.filter { it.resolvedType == EntryType.INCOME }
            LedgerTypeFilter.EXPENSE -> periodEntries.filter { it.resolvedType == EntryType.EXPENSE }
            LedgerTypeFilter.FUEL -> periodEntries.filter { it.resolvedCategory == EntryCategory.FUEL }
            LedgerTypeFilter.MAINTENANCE -> periodEntries.filter { it.resolvedCategory == EntryCategory.MAINTENANCE }
        }
        val query = searchQuery.trim().lowercase()
        if (query.isEmpty()) {
            byType
        } else {
            byType.filter { entry ->
                entry.resolvedCategory.labelTr.lowercase().contains(query) ||
                    entry.platform.lowercase().contains(query) ||
                    entry.maintenancePart.lowercase().contains(query) ||
                    entry.note.lowercase().contains(query)
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Period Segmented Switcher
            item {
                ModernSegmentedControl(
                    options = PeriodFilter.entries,
                    selected = periodFilter,
                    label = { it.labelTr },
                    tagFor = { "period_filter_${it.name.lowercase()}" },
                    onSelect = onPeriodFilterChange,
                )
            }

            // Net Profit Cockpit Hero Card
            item {
                val totalFlow = summary.totalIncome + summary.totalExpense
                val incomeRatio = if (totalFlow > 0.0) {
                    (summary.totalIncome / totalFlow).toFloat()
                } else {
                    1f
                }

                HeroAuraCard(
                    accentGlowColor = if (summary.netProfit >= 0.0) Emerald400 else Coral400,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${periodFilter.labelTr} Net Kar",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        Surface(
                            color = if (summary.netProfit >= 0.0) {
                                Emerald400.copy(alpha = 0.18f)
                            } else {
                                Coral400.copy(alpha = 0.22f)
                            },
                            border = BorderStroke(
                                1.dp,
                                (if (summary.netProfit >= 0.0) Emerald400 else Coral400).copy(alpha = 0.4f),
                            ),
                            shape = RoundedCornerShape(99.dp),
                        ) {
                            Text(
                                text = if (summary.totalIncome > 0.0) {
                                    "Marj %${summary.profitMarginPercent.toInt()}"
                                } else {
                                    "${summary.totalPackages} Paket"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (summary.netProfit >= 0.0) Emerald400 else Coral400,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AnimatedContent(
                        targetState = CourierFormatters.formatSignedTl(summary.netProfit),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "net_profit_anim",
                    ) { formattedProfit ->
                        Text(
                            text = formattedProfit,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (summary.netProfit >= 0.0) Color.White else Coral400,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("ledger_net_profit_text"),
                        )
                    }

                    if (totalFlow > 0.0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HeroRatioBar(
                            incomeRatio = incomeRatio,
                            positiveColor = Emerald400,
                            negativeColor = Coral400,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModernGlassMetricPill(
                            label = "Gelir",
                            value = CourierFormatters.formatTl(summary.totalIncome),
                            valueColor = Emerald400,
                            modifier = Modifier.weight(1f),
                        )
                        ModernGlassMetricPill(
                            label = "Gider",
                            value = CourierFormatters.formatTl(summary.totalExpense),
                            valueColor = Coral400,
                            modifier = Modifier.weight(1f),
                        )
                        ModernGlassMetricPill(
                            label = "Paket",
                            value = summary.totalPackages.toString(),
                            valueColor = Color.White,
                            modifier = Modifier.weight(0.72f),
                        )
                    }
                }
            }

            // Quick Entry Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onAddQuickIncome,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.income,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("quick_add_income_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Gelir Ekle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    OutlinedButton(
                        onClick = onAddQuickExpense,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, semanticColors.expense.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = semanticColors.expense,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("quick_add_expense_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = semanticColors.expense,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Gider Ekle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = semanticColors.expense,
                        )
                    }
                }
            }

            // Search & Type Filter
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Platform, yakıt, bakım veya not ara...",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Ara",
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Temizle",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_search_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LedgerTypeFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = typeFilter == filter,
                                onClick = { onTypeFilterChange(filter) },
                                shape = RoundedCornerShape(99.dp),
                                label = {
                                    Text(
                                        text = filter.labelTr,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = typeFilter == filter,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                                ),
                                modifier = Modifier.testTag("type_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Modern Transaction Card List
            if (filteredEntries.isNotEmpty()) {
                item {
                    ModernSectionHeader(
                        title = "İşlem Geçmişi",
                        badgeText = "${filteredEntries.size} kayıt",
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                itemsIndexed(filteredEntries, key = { _, item -> item.id }) { _, entry ->
                    LedgerTransactionCard(
                        entry = entry,
                        onClick = { onEntryClick(entry) },
                    )
                }
            } else {
                item {
                    EmptyLedgerCard(
                        hasAnyEntries = entries.isNotEmpty(),
                        onAddIncome = onAddQuickIncome,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerTransactionCard(
    entry: LedgerEntry,
    onClick: () -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val isIncome = entry.resolvedType == EntryType.INCOME
    val category = entry.resolvedCategory

    val badgeColor = when {
        category == EntryCategory.FUEL -> semanticColors.fuelContainer
        category == EntryCategory.MAINTENANCE -> semanticColors.maintenanceContainer
        isIncome -> semanticColors.incomeContainer
        else -> semanticColors.expenseContainer
    }
    val iconColor = when {
        category == EntryCategory.FUEL -> semanticColors.fuel
        category == EntryCategory.MAINTENANCE -> semanticColors.maintenance
        isIncome -> semanticColors.income
        else -> semanticColors.expense
    }
    val iconVector = when (category) {
        EntryCategory.FUEL -> Icons.Rounded.LocalGasStation
        EntryCategory.MAINTENANCE -> Icons.Rounded.Build
        else -> if (isIncome) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward
    }

    val detailText = buildString {
        if (entry.platform.isNotBlank()) append(entry.platform)
        if (entry.packageCount > 0L) {
            if (isNotEmpty()) append(" • ")
            append("${entry.packageCount} paket")
        }
        if (entry.odometerKm > 0L) {
            if (isNotEmpty()) append(" • ")
            append(CourierFormatters.formatKm(entry.odometerKm))
        }
        if (entry.maintenancePart.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(entry.maintenancePart)
        }
        if (isEmpty() && entry.note.isNotBlank()) append(entry.note)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("ledger_row_${entry.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = badgeColor,
                border = BorderStroke(1.dp, iconColor.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = category.labelTr,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.labelTr,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (detailText.isNotBlank()) {
                        "${CourierFormatters.formatShortDate(entry.entryDateEpochMs)} • $detailText"
                    } else {
                        CourierFormatters.formatShortDate(entry.entryDateEpochMs)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                color = (if (isIncome) semanticColors.incomeContainer else semanticColors.expenseContainer)
                    .copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = CourierFormatters.formatSignedTl(
                        if (isIncome) entry.amount else -entry.amount,
                        forceDecimals = true,
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isIncome) semanticColors.income else semanticColors.expense,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyLedgerCard(
    hasAnyEntries: Boolean,
    onAddIncome: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!hasAnyEntries) {
                Image(
                    painter = painterResource(id = R.drawable.img_courier_hero),
                    contentDescription = "Kurye Defteri başlangıç görseli",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium),
                    contentScale = ContentScale.Crop,
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = if (hasAnyEntries) {
                    "Bu filtrede kayıt bulunamadı"
                } else {
                    "İlk vardiya kaydını ekle"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasAnyEntries) {
                    "Farklı bir dönem veya kategori seçerek diğer işlemlerini görebilirsin."
                } else {
                    "Günlük paket gelirlerini, yakıt fişlerini ve bakım masraflarını ekleyerek tabloyu oluştur."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!hasAnyEntries) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAddIncome,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("İlk Geliri Ekle")
                }
            }
        }
    }
}
