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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.AdminConfig
import com.example.data.ManagedUserRow
import com.example.ui.theme.Coral400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.LocalCourierColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.util.CourierFormatters
import com.example.viewmodel.AdminFilter
import com.example.viewmodel.AdminUiControls
import com.example.viewmodel.UiState

@Composable
fun AdminPanelScreen(
    usersState: UiState<List<ManagedUserRow>>,
    controls: AdminUiControls,
    onSearchChange: (String) -> Unit,
    onFilterChange: (AdminFilter) -> Unit,
    onBanUser: (ManagedUserRow, String, () -> Unit) -> Unit,
    onUnbanUser: (ManagedUserRow) -> Unit,
    onDeleteUser: (ManagedUserRow, Boolean, () -> Unit) -> Unit,
) {
    var pendingBanUser by remember { mutableStateOf<ManagedUserRow?>(null) }
    var pendingDeleteUser by remember { mutableStateOf<ManagedUserRow?>(null) }

    when (usersState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Kullanıcılar yükleniyor...",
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
                            text = "Yönetici Paneli Yüklenemedi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = usersState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val allUsers = usersState.data
            val bannedCount = remember(allUsers) { allUsers.count { it.isBanned } }
            val activeCount = allUsers.size - bannedCount

            val filteredUsers = remember(allUsers, controls.filter, controls.searchQuery) {
                val byStatus = when (controls.filter) {
                    AdminFilter.ALL -> allUsers
                    AdminFilter.ACTIVE -> allUsers.filter { !it.isBanned }
                    AdminFilter.BANNED -> allUsers.filter { it.isBanned }
                }
                val q = controls.searchQuery.trim().lowercase()
                if (q.isEmpty()) {
                    byStatus
                } else {
                    byStatus.filter { user ->
                        user.displayName.lowercase().contains(q) ||
                            (user.email?.lowercase()?.contains(q) == true) ||
                            user.userId.lowercase().contains(q)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_panel_screen"),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        AdminSummaryHeroCard(
                            totalUsers = allUsers.size,
                            activeUsers = activeCount,
                            bannedUsers = bannedCount,
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = controls.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("İsim, e-posta veya UID ara...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (controls.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Aramayı Temizle",
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_search_input"),
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AdminFilter.entries.forEach { filter ->
                                val count = when (filter) {
                                    AdminFilter.ALL -> allUsers.size
                                    AdminFilter.ACTIVE -> activeCount
                                    AdminFilter.BANNED -> bannedCount
                                }
                                FilterChip(
                                    selected = controls.filter == filter,
                                    onClick = { onFilterChange(filter) },
                                    label = {
                                        Text(
                                            text = "${filter.labelTr} ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.testTag("admin_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    if (filteredUsers.isEmpty()) {
                        item {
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
                                        modifier = Modifier.size(38.dp),
                                    )
                                    Text(
                                        text = "Eşleşen Kullanıcı Yok",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "Filtre veya arama terimini değiştirerek tekrar deneyin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredUsers,
                            key = { it.userId },
                        ) { user ->
                            ManagedUserCard(
                                user = user,
                                isBusy = controls.isBusy,
                                onBanClick = { pendingBanUser = user },
                                onUnbanClick = { onUnbanUser(user) },
                                onDeleteClick = { pendingDeleteUser = user },
                            )
                        }
                    }
                }
            }

            val banTarget = pendingBanUser
            if (banTarget != null) {
                BanUserDialog(
                    user = banTarget,
                    isBusy = controls.isBusy,
                    onDismiss = { pendingBanUser = null },
                    onConfirm = { reason ->
                        onBanUser(banTarget, reason) {
                            pendingBanUser = null
                        }
                    },
                )
            }

            val deleteTarget = pendingDeleteUser
            if (deleteTarget != null) {
                DeleteUserDialog(
                    user = deleteTarget,
                    isBusy = controls.isBusy,
                    onDismiss = { pendingDeleteUser = null },
                    onConfirm = { alsoBan ->
                        onDeleteUser(deleteTarget, alsoBan) {
                            pendingDeleteUser = null
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AdminSummaryHeroCard(
    totalUsers: Int,
    activeUsers: Int,
    bannedUsers: Int,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(colors = listOf(Slate950, Slate900, Slate800))
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Emerald400.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = Emerald400,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tam Yetkili Yönetici Paneli",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = AdminConfig.ADMIN_EMAIL,
                            style = MaterialTheme.typography.labelSmall,
                            color = Slate400,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AdminHeroStat("Toplam", "$totalUsers", Slate200, Modifier.weight(1f))
                    AdminHeroStat("İzinli", "$activeUsers", Emerald400, Modifier.weight(1f))
                    AdminHeroStat("Banlı", "$bannedUsers", Coral400, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AdminHeroStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.06f),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Slate400,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = valueColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ManagedUserCard(
    user: ManagedUserRow,
    isBusy: Boolean,
    onBanClick: () -> Unit,
    onUnbanClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val semanticColors = LocalCourierColors.current
    val lb = user.leaderboardEntry

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (user.isBanned) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = when {
            user.isBanned -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
            user.isSelfAdmin -> BorderStroke(1.2.dp, semanticColors.income.copy(alpha = 0.65f))
            else -> null
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${user.userId}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (user.isSelfAdmin) {
                            StatusPill("Yönetici", semanticColors.incomeContainer, semanticColors.onIncomeContainer)
                        } else if (user.isBanned) {
                            StatusPill("Banlı", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        } else {
                            StatusPill("İzinli", semanticColors.incomeContainer, semanticColors.onIncomeContainer)
                        }
                    }

                    Text(
                        text = user.email ?: "E-posta henüz senkronize edilmedi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "UID: ${user.userId.take(12)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }

                if (lb != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = CourierFormatters.formatTl(lb.totalIncome),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = semanticColors.income,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${lb.totalPackages} paket",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (user.banRecord != null && user.banRecord.reason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Ban gerekçesi: ${user.banRecord.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (!user.isSelfAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (user.isBanned) {
                        Button(
                            onClick = onUnbanClick,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semanticColors.income,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_unban_button_${user.userId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "İzin Ver",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onBanClick,
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_ban_button_${user.userId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Banla",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onDeleteClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_delete_button_${user.userId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sil",
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun BanUserDialog(
    user: ManagedUserRow,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Kullanıcıyı Banla") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${user.displayName} kullanıcısının uygulamayı kullanması ve veri yazması engellenecek, ayrıca sıralamadan kaldırılacak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 200) reason = it },
                    label = { Text("Engelleme Gerekçesi (İsteğe Bağlı)") },
                    supportingText = { Text("${reason.length}/200") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_ban_reason_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("confirm_ban_user_button"),
            ) {
                Text(if (isBusy) "İşleniyor..." else "Banla")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Vazgeç")
            }
        },
    )
}

@Composable
private fun DeleteUserDialog(
    user: ManagedUserRow,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    var alsoBan by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Kullanıcıyı ve Kayıtlarını Sil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${user.displayName} kullanıcısının sıralama verileri, günlük geçmişi, dizin kaydı ve tüm gelir-gider defteri kalıcı olarak silinecek.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = alsoBan,
                        onCheckedChange = { alsoBan = it },
                    )
                    Text(
                        text = "Tekrar giriş yapmasını engelle (banla)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(alsoBan) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("confirm_delete_user_button"),
            ) {
                Text(if (isBusy) "Siliniyor..." else "Kalıcı Olarak Sil")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Vazgeç")
            }
        },
    )
}
