package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LeaderboardEntry
import com.example.model.LeaderboardSortMetric
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber500
import com.example.ui.theme.Amber600
import com.example.ui.theme.Amber900
import com.example.ui.theme.Emerald400
import com.example.ui.theme.LocalCourierColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.util.CourierAnalytics
import com.example.util.CourierFormatters
import com.example.viewmodel.UiState

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String,
    defaultDisplayName: String,
    selectedMetric: LeaderboardSortMetric,
    isSaving: Boolean,
    onMetricChange: (LeaderboardSortMetric) -> Unit,
    onSaveDisplayName: (String, () -> Unit) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    var showEditNameDialog by remember { mutableStateOf(false) }

    when (leaderboardState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Kurye sıralaması yükleniyor...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Sıralama Alınamadı",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = leaderboardState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val rankedEntries = remember(leaderboardState.data, selectedMetric) {
                CourierAnalytics.rankLeaderboard(leaderboardState.data, selectedMetric)
            }
            val myIndex = remember(rankedEntries, currentUserId) {
                rankedEntries.indexOfFirst { it.userId == currentUserId }
            }
            val myEntry = if (myIndex >= 0) rankedEntries[myIndex] else null
            val currentName = myEntry?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName
            val leaderEntry = rankedEntries.firstOrNull()

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Hero Rank Card for Current User
                    item {
                        MyRankHeroCard(
                            myRank = if (myIndex >= 0) myIndex + 1 else null,
                            totalCouriers = rankedEntries.size,
                            myEntry = myEntry,
                            leaderEntry = leaderEntry,
                            displayName = currentName,
                            metric = selectedMetric,
                            onEditName = { showEditNameDialog = true },
                            onClick = { if (myEntry != null) onOpenProfile(myEntry.userId) },
                        )
                    }

                    // Sort Metric Chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LeaderboardSortMetric.entries.forEach { metric ->
                                FilterChip(
                                    selected = selectedMetric == metric,
                                    onClick = { onMetricChange(metric) },
                                    label = {
                                        Text(
                                            text = metric.labelTr,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.testTag("leaderboard_metric_${metric.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    if (rankedEntries.isEmpty()) {
                        item {
                            EmptyLeaderboardCard()
                        }
                    } else {
                        // Top 3 Podium Showcase when at least 2 couriers exist
                        if (rankedEntries.size >= 2) {
                            item {
                                PodiumShowcase(
                                    topEntries = rankedEntries.take(3),
                                    currentUserId = currentUserId,
                                    metric = selectedMetric,
                                    onOpenProfile = onOpenProfile,
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tüm Kuryeler (${selectedMetric.labelTr})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${rankedEntries.size} kişi • profile dokun",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        itemsIndexed(
                            items = rankedEntries,
                            key = { _, item -> item.userId },
                        ) { index, entry ->
                            LeaderboardRowCard(
                                rank = index + 1,
                                entry = entry,
                                isCurrentUser = entry.userId == currentUserId,
                                metric = selectedMetric,
                                onClick = { onOpenProfile(entry.userId) },
                            )
                        }
                    }
                }
            }

            if (showEditNameDialog) {
                EditDisplayNameDialog(
                    initialName = currentName,
                    isSaving = isSaving,
                    onDismiss = { showEditNameDialog = false },
                    onConfirm = { updatedName ->
                        onSaveDisplayName(updatedName) {
                            showEditNameDialog = false
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MyRankHeroCard(
    myRank: Int?,
    totalCouriers: Int,
    myEntry: LeaderboardEntry?,
    leaderEntry: LeaderboardEntry?,
    displayName: String,
    metric: LeaderboardSortMetric,
    onEditName: () -> Unit,
    onClick: () -> Unit,
) {
    val myValue = myEntry?.metricValue(metric) ?: 0.0
    val leaderValue = leaderEntry?.metricValue(metric) ?: 0.0
    val gapToLeader = (leaderValue - myValue).coerceAtLeast(0.0)

    Card(
        onClick = onClick,
        enabled = myEntry != null,
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_hero_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Slate950, Slate900, Slate800)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Amber500.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = Amber500,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Senin Sıralaman",
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate400,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                IconButton(
                                    onClick = onEditName,
                                    modifier = Modifier.testTag("edit_leaderboard_name_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Sıralama Adını Düzenle",
                                        tint = Slate200,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = if (myRank == 1) Amber500 else Emerald400.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = if (myRank != null) "#$myRank / $totalCouriers" else "Senkronize...",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (myRank == 1) Slate950 else Emerald400,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("my_rank_badge"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = metric.labelTr,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400,
                        )
                        Text(
                            text = if (metric == LeaderboardSortMetric.NET_PROFIT) {
                                CourierFormatters.formatSignedTl(myValue)
                            } else {
                                CourierFormatters.formatTl(myValue)
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                            color = Emerald400,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = when {
                                myRank == 1 && totalCouriers > 0 -> "Lider koltuğundasın!"
                                myRank != null && gapToLeader > 0.0 -> "1. ile fark: ${CourierFormatters.formatTl(gapToLeader)}"
                                else -> "${myEntry?.totalPackages ?: 0} paket teslimatı"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (myRank == 1) Amber500 else Slate200,
                            textAlign = TextAlign.End,
                        )
                        Text(
                            text = "${myEntry?.totalPackages ?: 0} paket • Net ${CourierFormatters.formatTl(myEntry?.netProfit ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumShowcase(
    topEntries: List<LeaderboardEntry>,
    currentUserId: String,
    metric: LeaderboardSortMetric,
    onOpenProfile: (String) -> Unit,
) {
    // Reorder visually for podium: [2nd, 1st, 3rd] when 3 items exist, or [1st, 2nd] for 2 items
    val orderedSlots = remember(topEntries) {
        when (topEntries.size) {
            1 -> listOf(1 to topEntries[0])
            2 -> listOf(1 to topEntries[0], 2 to topEntries[1])
            else -> listOf(2 to topEntries[1], 1 to topEntries[0], 3 to topEntries[2])
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        orderedSlots.forEach { (rank, entry) ->
            PodiumCard(
                rank = rank,
                entry = entry,
                isCurrentUser = entry.userId == currentUserId,
                metric = metric,
                onClick = { onOpenProfile(entry.userId) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PodiumCard(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean,
    metric: LeaderboardSortMetric,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalCourierColors.current
    val medalColor = when (rank) {
        1 -> Amber500
        2 -> Slate400
        else -> Color(0xFFCD7F32)
    }
    val topPadding = when (rank) {
        1 -> 16.dp
        2 -> 12.dp
        else -> 10.dp
    }
    val metricAmount = entry.metricValue(metric)

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (rank == 1 || isCurrentUser) {
            BorderStroke(1.5.dp, if (rank == 1) Amber500 else MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = topPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = medalColor.copy(alpha = 0.18f),
                shape = CircleShape,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MilitaryTech,
                        contentDescription = "$rank. sıra",
                        tint = medalColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = medalColor,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (metric == LeaderboardSortMetric.NET_PROFIT) {
                    CourierFormatters.formatSignedTl(metricAmount)
                } else {
                    CourierFormatters.formatTl(metricAmount)
                },
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = if (metricAmount >= 0.0) semanticColors.income else semanticColors.expense,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = "${entry.totalPackages} paket",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean,
    metric: LeaderboardSortMetric,
    onClick: () -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val metricValue = entry.metricValue(metric)

    val rankBg = when (rank) {
        1 -> Amber100
        2 -> Slate200
        3 -> Color(0xFFF3E5D8)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val rankTextColor = when (rank) {
        1 -> Amber900
        2 -> Slate900
        3 -> Color(0xFF7C3E1D)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isCurrentUser) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_row_$rank"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Rank Pill
            Surface(
                color = rankBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = rankTextColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Name & Secondary Metrics
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "Sen",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${entry.totalPackages} paket • Net ${CourierFormatters.formatTl(entry.netProfit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Metric Amount + Chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (metric == LeaderboardSortMetric.NET_PROFIT) {
                            CourierFormatters.formatSignedTl(metricValue)
                        } else {
                            CourierFormatters.formatTl(metricValue)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                        color = if (metricValue >= 0.0) semanticColors.income else semanticColors.expense,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Gider: ${CourierFormatters.formatTl(entry.totalExpense)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Profili Görüntüle",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyLeaderboardCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = "Henüz Sıralama Verisi Yok",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Kayıtlı kullanıcılar kazanç ekledikçe sıralama burada otomatik olarak güncellenir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EditDisplayNameDialog(
    initialName: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = text.trim()
    val isValid = trimmed.length in 1..40

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Sıralama Adın") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Diğer kuryelere gösterilecek adınızı belirleyin. E-posta adresiniz hiçbir zaman paylaşılmaz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 40) text = it },
                    label = { Text("Kurye Adı / Rumuz") },
                    singleLine = true,
                    isError = text.isNotEmpty() && !isValid,
                    supportingText = {
                        Text("${trimmed.length}/40 karakter")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leaderboard_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed) },
                enabled = isValid && !isSaving,
                modifier = Modifier.testTag("save_leaderboard_name_button"),
            ) {
                Text(if (isSaving) "Kaydediliyor..." else "Kaydet")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
            ) {
                Text("Vazgeç")
            }
        },
    )
}
