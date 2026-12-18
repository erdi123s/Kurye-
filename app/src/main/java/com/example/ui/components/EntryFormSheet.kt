package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LedgerEntry
import com.example.ui.theme.LocalCourierColors
import com.example.util.CourierFormatters
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryFormSheet(
    initialEntry: LedgerEntry?,
    defaultType: EntryType,
    defaultCategory: EntryCategory,
    latestOdometerKm: Long,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit,
    onDelete: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semanticColors = LocalCourierColors.current
    val isEditing = initialEntry != null && initialEntry.id.isNotBlank()

    var selectedType by remember(initialEntry) {
        mutableStateOf(initialEntry?.resolvedType ?: defaultType)
    }
    var selectedCategory by remember(initialEntry) {
        mutableStateOf(initialEntry?.resolvedCategory ?: defaultCategory)
    }
    var amountText by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null && initialEntry.amount > 0.0) {
                if (initialEntry.amount % 1.0 == 0.0) initialEntry.amount.toLong().toString()
                else initialEntry.amount.toString()
            } else ""
        )
    }
    var entryDateMs by remember(initialEntry) {
        mutableLongStateOf(
            initialEntry?.entryDateEpochMs?.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
    var platformText by remember(initialEntry) {
        mutableStateOf(initialEntry?.platform ?: "")
    }
    var packageCountText by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null && initialEntry.packageCount > 0L) initialEntry.packageCount.toString()
            else ""
        )
    }
    var odometerText by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null && initialEntry.odometerKm > 0L) initialEntry.odometerKm.toString()
            else ""
        )
    }
    var fuelLitersText by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null && initialEntry.fuelLiters > 0.0) initialEntry.fuelLiters.toString()
            else ""
        )
    }
    var maintenancePartText by remember(initialEntry) {
        mutableStateOf(initialEntry?.maintenancePart ?: "")
    }
    var nextServiceKmText by remember(initialEntry) {
        mutableStateOf(
            if (initialEntry != null && initialEntry.nextServiceKm > 0L) initialEntry.nextServiceKm.toString()
            else ""
        )
    }
    var noteText by remember(initialEntry) {
        mutableStateOf(initialEntry?.note ?: "")
    }

    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isEditing) "Kaydı Düzenle" else "Yeni Kayıt Ekle",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isEditing) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_entry_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Kaydı Sil",
                            tint = semanticColors.expense,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Income / Expense Segmented Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EntryType.entries.forEach { type ->
                    val isSelected = selectedType == type
                    val bgColor = when {
                        isSelected && type == EntryType.INCOME -> semanticColors.income
                        isSelected && type == EntryType.EXPENSE -> semanticColors.expense
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .clickable {
                                selectedType = type
                                if (selectedCategory.entryType != type) {
                                    selectedCategory = EntryCategory.forType(type).first()
                                }
                            }
                            .padding(vertical = 12.dp)
                            .testTag("type_toggle_${type.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (type == EntryType.INCOME) {
                                    Icons.Rounded.ArrowUpward
                                } else {
                                    Icons.Rounded.ArrowDownward
                                },
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = type.labelTr,
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Categories
            Text(
                text = "Kategori",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EntryCategory.forType(selectedType).forEach { category ->
                    val selected = selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = category },
                        label = {
                            Text(
                                text = category.labelTr,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingIcon = when (category) {
                            EntryCategory.FUEL -> {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalGasStation,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            EntryCategory.MAINTENANCE -> {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Build,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            else -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when {
                                category == EntryCategory.FUEL -> semanticColors.fuelContainer
                                category == EntryCategory.MAINTENANCE -> semanticColors.maintenanceContainer
                                selectedType == EntryType.INCOME -> semanticColors.incomeContainer
                                else -> semanticColors.expenseContainer
                            },
                            selectedLabelColor = when {
                                category == EntryCategory.FUEL -> semanticColors.onFuelContainer
                                category == EntryCategory.MAINTENANCE -> semanticColors.onMaintenanceContainer
                                selectedType == EntryType.INCOME -> semanticColors.onIncomeContainer
                                else -> semanticColors.onExpenseContainer
                            },
                        ),
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Amount + Date Row
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    amountText = input.replace(',', '.')
                    validationError = null
                },
                label = { Text("Tutar (₺) *") },
                placeholder = { Text("Örn. 450") },
                prefix = { Text("₺ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Date Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val todayMs = remember { System.currentTimeMillis() }
                val yesterdayMs = remember {
                    Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
                }
                val isToday = isSameDay(entryDateMs, todayMs)
                val isYesterday = isSameDay(entryDateMs, yesterdayMs)

                FilterChip(
                    selected = isToday,
                    onClick = { entryDateMs = System.currentTimeMillis() },
                    label = { Text("Bugün") },
                )
                FilterChip(
                    selected = isYesterday,
                    onClick = { entryDateMs = yesterdayMs },
                    label = { Text("Dün") },
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = CourierFormatters.formatFullDate(entryDateMs),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Platform / Station Quick Suggestions
            val suggestions = when {
                selectedType == EntryType.INCOME -> listOf("Trendyol Go", "Yemeksepeti", "Getir", "Migros")
                selectedCategory == EntryCategory.FUEL -> listOf("Opet", "Shell", "Petrol Ofisi", "BP")
                selectedCategory == EntryCategory.MAINTENANCE -> listOf("Yetkili Servis", "Moto Tamir", "Lastikçi")
                else -> emptyList()
            }

            if (suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.forEach { preset ->
                        FilterChip(
                            selected = platformText.equals(preset, ignoreCase = true),
                            onClick = {
                                platformText = if (platformText == preset) "" else preset
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            OutlinedTextField(
                value = platformText,
                onValueChange = { if (it.length <= 60) platformText = it },
                label = {
                    Text(
                        when {
                            selectedType == EntryType.INCOME -> "Platform / Firma (İsteğe bağlı)"
                            selectedCategory == EntryCategory.FUEL -> "İstasyon (İsteğe bağlı)"
                            selectedCategory == EntryCategory.MAINTENANCE -> "Servis / Usta (İsteğe bağlı)"
                            else -> "Yer / Firma (İsteğe bağlı)"
                        }
                    )
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("platform_input"),
            )

            // Contextual Fields: Income -> Package Count
            if (selectedType == EntryType.INCOME) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = packageCountText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 5) packageCountText = input
                    },
                    label = { Text("Teslim Edilen Paket Sayısı (İsteğe bağlı)") },
                    placeholder = { Text("Örn. 28") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("package_count_input"),
                )
            }

            // Contextual Fields: Fuel -> Odometer Km + Fuel Liters
            if (selectedCategory == EntryCategory.FUEL) {
                Spacer(modifier = Modifier.height(12.dp))
                if (latestOdometerKm > 0L) {
                    Surface(
                        color = semanticColors.fuelContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        Text(
                            text = "Son kayıtlı sayaç: ${CourierFormatters.formatKm(latestOdometerKm)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = semanticColors.onFuelContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = odometerText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 7) {
                                odometerText = input
                                validationError = null
                            }
                        },
                        label = { Text("Kilometre (km) *") },
                        placeholder = { Text("Örn. 24350") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("odometer_km_input"),
                    )
                    OutlinedTextField(
                        value = fuelLitersText,
                        onValueChange = { input ->
                            fuelLitersText = input.replace(',', '.')
                            validationError = null
                        },
                        label = { Text("Litre (L)") },
                        placeholder = { Text("Örn. 9.5") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fuel_liters_input"),
                    )
                }
            }

            // Contextual Fields: Maintenance -> Odometer Km + Part + Next Service Km
            if (selectedCategory == EntryCategory.MAINTENANCE) {
                Spacer(modifier = Modifier.height(12.dp))
                val partPresets = listOf("Yağ Değişimi", "Lastik", "Fren Balatası", "Zincir / Dişli", "Periyodik Bakım")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    partPresets.forEach { part ->
                        FilterChip(
                            selected = maintenancePartText.equals(part, ignoreCase = true),
                            onClick = {
                                maintenancePartText = if (maintenancePartText == part) "" else part
                            },
                            label = { Text(part, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = maintenancePartText,
                    onValueChange = { if (it.length <= 80) maintenancePartText = it },
                    label = { Text("Bakım / Parça Açıklaması") },
                    placeholder = { Text("Örn. Motor yağı ve filtre değişimi") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maintenance_part_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = odometerText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 7) {
                                odometerText = input
                                validationError = null
                            }
                        },
                        label = { Text("Kilometre (km) *") },
                        placeholder = { Text("Örn. 24000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("odometer_km_input"),
                    )
                    OutlinedTextField(
                        value = nextServiceKmText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 7) {
                                nextServiceKmText = input
                                validationError = null
                            }
                        },
                        label = { Text("Sonraki Bakım (km)") },
                        placeholder = { Text("Örn. 27000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("next_service_km_input"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 240) noteText = it },
                label = { Text("Not (İsteğe bağlı)") },
                placeholder = { Text("Kısa açıklama ekle...") },
                maxLines = 2,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input"),
            )

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0 || amount > 1_000_000.0) {
                        validationError = "Lütfen 0 ile 1.000.000 TL arasında geçerli bir tutar girin."
                        return@Button
                    }

                    val packageCount = packageCountText.trim().toLongOrNull() ?: 0L
                    if (packageCount !in 0L..10_000L) {
                        validationError = "Paket sayısı 0 ile 10.000 arasında olmalıdır."
                        return@Button
                    }

                    val km = odometerText.trim().toLongOrNull() ?: 0L
                    if ((selectedCategory == EntryCategory.FUEL || selectedCategory == EntryCategory.MAINTENANCE) && km <= 0L) {
                        validationError = "Yakıt ve bakım kayıtları için güncel kilometre bilgisini girin."
                        return@Button
                    }
                    if (km !in 0L..2_000_000L) {
                        validationError = "Kilometre 0 ile 2.000.000 km arasında olmalıdır."
                        return@Button
                    }

                    val liters = fuelLitersText.trim().toDoubleOrNull() ?: 0.0
                    if (liters !in 0.0..500.0) {
                        validationError = "Yakıt miktarı 0 ile 500 litre arasında olmalıdır."
                        return@Button
                    }

                    val nextKm = nextServiceKmText.trim().toLongOrNull() ?: 0L
                    if (nextKm !in 0L..2_000_000L) {
                        validationError = "Sonraki bakım kilometresi geçersiz."
                        return@Button
                    }

                    val resultEntry = LedgerEntry(
                        id = initialEntry?.id ?: "",
                        userId = initialEntry?.userId ?: "",
                        type = selectedType.name,
                        category = selectedCategory.name,
                        amount = amount,
                        entryDateEpochMs = entryDateMs,
                        platform = platformText.trim(),
                        packageCount = if (selectedType == EntryType.INCOME) packageCount else 0L,
                        odometerKm = if (selectedCategory == EntryCategory.FUEL || selectedCategory == EntryCategory.MAINTENANCE) km else 0L,
                        fuelLiters = if (selectedCategory == EntryCategory.FUEL) liters else 0.0,
                        maintenancePart = if (selectedCategory == EntryCategory.MAINTENANCE) maintenancePartText.trim() else "",
                        nextServiceKm = if (selectedCategory == EntryCategory.MAINTENANCE) nextKm else 0L,
                        note = noteText.trim(),
                        createdAt = initialEntry?.createdAt,
                        updatedAt = initialEntry?.updatedAt,
                    )
                    onSave(resultEntry)
                },
                enabled = !isSaving,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_entry_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isEditing) "Değişiklikleri Kaydet" else "Kaydı Ekle",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = entryDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedUtcStart ->
                            val pickedCal = Calendar.getInstance().apply {
                                timeInMillis = pickedUtcStart
                            }
                            val currentCal = Calendar.getInstance().apply {
                                timeInMillis = entryDateMs
                            }
                            pickedCal.set(Calendar.HOUR_OF_DAY, currentCal.get(Calendar.HOUR_OF_DAY))
                            pickedCal.set(Calendar.MINUTE, currentCal.get(Calendar.MINUTE))
                            entryDateMs = pickedCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Seç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("İptal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && isEditing) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Kaydı Sil") },
            text = { Text("Bu gelir/gider kaydını kalıcı olarak silmek istediğinize emin misiniz?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(initialEntry.id)
                    }
                ) {
                    Text("Sil", color = semanticColors.expense, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}

private fun isSameDay(firstMs: Long, secondMs: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = firstMs }
    val c2 = Calendar.getInstance().apply { timeInMillis = secondMs }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}
