package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class EntryType(val labelTr: String) {
    INCOME("Gelir"),
    EXPENSE("Gider");

    companion object {
        fun fromRaw(raw: String?): EntryType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class EntryCategory(
    val labelTr: String,
    val entryType: EntryType,
) {
    PACKAGE_FEE("Paket Ücreti", EntryType.INCOME),
    TIP("Bahşiş", EntryType.INCOME),
    BONUS("Prim / Kampanya", EntryType.INCOME),
    OTHER_INCOME("Diğer Gelir", EntryType.INCOME),
    FUEL("Yakıt", EntryType.EXPENSE),
    MAINTENANCE("Araç Bakımı", EntryType.EXPENSE),
    EQUIPMENT("Ekipman", EntryType.EXPENSE),
    PHONE_DATA("İnternet / Hat", EntryType.EXPENSE),
    TAX_INSURANCE("Vergi / Sigorta", EntryType.EXPENSE),
    FOOD_DRINK("Yemek / İçecek", EntryType.EXPENSE),
    OTHER_EXPENSE("Diğer Gider", EntryType.EXPENSE);

    companion object {
        fun fromRaw(raw: String?): EntryCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER_EXPENSE

        fun forType(type: EntryType): List<EntryCategory> =
            entries.filter { it.entryType == type }
    }
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = EntryType.INCOME.name,
    val category: String = EntryCategory.PACKAGE_FEE.name,
    val amount: Double = 0.0,
    val entryDateEpochMs: Long = 0L,
    val platform: String = "",
    val packageCount: Long = 0L,
    val odometerKm: Long = 0L,
    val fuelLiters: Double = 0.0,
    val maintenancePart: String = "",
    val nextServiceKm: Long = 0L,
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val resolvedType: EntryType
        get() = EntryType.fromRaw(type)

    val resolvedCategory: EntryCategory
        get() = EntryCategory.fromRaw(category)

    fun toCreateMap(authenticatedUid: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUid,
        "type" to resolvedType.name,
        "category" to resolvedCategory.name,
        "amount" to amount,
        "entryDateEpochMs" to entryDateEpochMs,
        "platform" to platform.trim().take(60),
        "packageCount" to packageCount.coerceIn(0L, 10_000L),
        "odometerKm" to odometerKm.coerceIn(0L, 2_000_000L),
        "fuelLiters" to fuelLiters.coerceIn(0.0, 500.0),
        "maintenancePart" to maintenancePart.trim().take(80),
        "nextServiceKm" to nextServiceKm.coerceIn(0L, 2_000_000L),
        "note" to note.trim().take(240),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "type" to resolvedType.name,
        "category" to resolvedCategory.name,
        "amount" to amount,
        "entryDateEpochMs" to entryDateEpochMs,
        "platform" to platform.trim().take(60),
        "packageCount" to packageCount.coerceIn(0L, 10_000L),
        "odometerKm" to odometerKm.coerceIn(0L, 2_000_000L),
        "fuelLiters" to fuelLiters.coerceIn(0.0, 500.0),
        "maintenancePart" to maintenancePart.trim().take(80),
        "nextServiceKm" to nextServiceKm.coerceIn(0L, 2_000_000L),
        "note" to note.trim().take(240),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

enum class LeaderboardSortMetric(val labelTr: String) {
    TOTAL_INCOME("Toplam Kazanç"),
    WEEKLY_INCOME("Bu Hafta"),
    MONTHLY_INCOME("Bu Ay"),
    NET_PROFIT("Net Kar"),
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val totalIncome: Double = 0.0,
    val weeklyIncome: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalPackages: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun metricValue(metric: LeaderboardSortMetric): Double = when (metric) {
        LeaderboardSortMetric.TOTAL_INCOME -> totalIncome
        LeaderboardSortMetric.WEEKLY_INCOME -> weeklyIncome
        LeaderboardSortMetric.MONTHLY_INCOME -> monthlyIncome
        LeaderboardSortMetric.NET_PROFIT -> netProfit
    }

    fun toCreateMap(authenticatedUid: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUid,
        "displayName" to displayName.trim().ifBlank { "Kurye" }.take(40),
        "totalIncome" to totalIncome.coerceIn(0.0, 100_000_000.0),
        "weeklyIncome" to weeklyIncome.coerceIn(0.0, 100_000_000.0),
        "monthlyIncome" to monthlyIncome.coerceIn(0.0, 100_000_000.0),
        "totalExpense" to totalExpense.coerceIn(0.0, 100_000_000.0),
        "netProfit" to netProfit.coerceIn(-100_000_000.0, 100_000_000.0),
        "totalPackages" to totalPackages.coerceIn(0L, 1_000_000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "displayName" to displayName.trim().ifBlank { "Kurye" }.take(40),
        "totalIncome" to totalIncome.coerceIn(0.0, 100_000_000.0),
        "weeklyIncome" to weeklyIncome.coerceIn(0.0, 100_000_000.0),
        "monthlyIncome" to monthlyIncome.coerceIn(0.0, 100_000_000.0),
        "totalExpense" to totalExpense.coerceIn(0.0, 100_000_000.0),
        "netProfit" to netProfit.coerceIn(-100_000_000.0, 100_000_000.0),
        "totalPackages" to totalPackages.coerceIn(0L, 1_000_000L),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CourierDailyStat(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayKey: String = "",
    val dayEpochMs: Long = 0L,
    val income: Double = 0.0,
    val packageCount: Long = 0L,
    val entryCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(authenticatedUid: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUid,
        "dayKey" to dayKey.trim().take(16),
        "dayEpochMs" to dayEpochMs.coerceAtLeast(1L),
        "income" to income.coerceIn(0.0, 100_000_000.0),
        "packageCount" to packageCount.coerceIn(0L, 100_000L),
        "entryCount" to entryCount.coerceIn(0L, 10_000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "dayEpochMs" to dayEpochMs.coerceAtLeast(1L),
        "income" to income.coerceIn(0.0, 100_000_000.0),
        "packageCount" to packageCount.coerceIn(0L, 100_000L),
        "entryCount" to entryCount.coerceIn(0L, 10_000L),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(authenticatedUid: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUid,
        "displayName" to displayName.trim().ifBlank { "Kurye" }.take(40),
        "email" to email.trim().take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "displayName" to displayName.trim().ifBlank { "Kurye" }.take(40),
        "email" to email.trim().take(120),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class BannedUserRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val reason: String = "",
    val bannedByEmail: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(adminEmail: String): Map<String, Any> = mapOf(
        "userId" to userId.trim(),
        "displayName" to displayName.trim().ifBlank { "Kurye" }.take(40),
        "reason" to reason.trim().take(200),
        "bannedByEmail" to adminEmail.trim().take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}



