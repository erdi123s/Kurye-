package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CourierFormatters {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    private val currencyFormat = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
    }

    private val currencyExactFormat = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    private val integerFormat = NumberFormat.getIntegerInstance(trLocale)

    private val shortDateFormat = SimpleDateFormat("dd MMM", trLocale)
    private val fullDateFormat = SimpleDateFormat("dd MMM yyyy", trLocale)
    private val dayOfWeekShortFormat = SimpleDateFormat("EEE", trLocale)
    private val dayMonthTimeFormat = SimpleDateFormat("dd MMM • HH:mm", trLocale)

    fun formatTl(amount: Double, forceDecimals: Boolean = false): String {
        val formatted = if (forceDecimals || (amount % 1.0 != 0.0)) {
            currencyExactFormat.format(amount)
        } else {
            currencyFormat.format(amount)
        }
        return "₺$formatted"
    }

    fun formatSignedTl(amount: Double, forceDecimals: Boolean = false): String {
        val absVal = kotlin.math.abs(amount)
        val base = formatTl(absVal, forceDecimals)
        return when {
            amount > 0.0 -> "+$base"
            amount < 0.0 -> "-$base"
            else -> base
        }
    }

    fun formatKm(km: Long): String = "${integerFormat.format(km)} km"

    fun formatLiters(liters: Double): String {
        val formatted = currencyFormat.format(liters)
        return "$formatted L"
    }

    private val fullDateWithDayFormat = SimpleDateFormat("dd MMM yyyy • EEE", trLocale)

    fun formatShortDate(epochMs: Long): String = shortDateFormat.format(Date(epochMs))

    fun formatFullDate(epochMs: Long): String = fullDateFormat.format(Date(epochMs))

    fun formatFullDateWithDay(epochMs: Long): String =
        fullDateWithDayFormat.format(Date(epochMs)).replace(".", "")

    fun formatDayOfWeekShort(epochMs: Long): String =
        dayOfWeekShortFormat.format(Date(epochMs)).replace(".", "")

    fun formatDateTime(epochMs: Long): String = dayMonthTimeFormat.format(Date(epochMs))
}
