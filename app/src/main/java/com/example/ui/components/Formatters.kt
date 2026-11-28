package com.example.ui.components

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val inrDecimalFormat = DecimalFormat("#,##,##0.00")

    fun formatPrice(value: Double, isIndex: Boolean = false): String {
        val formatted = inrDecimalFormat.format(value)
        return if (isIndex) formatted else "₹$formatted"
    }

    fun formatInr(value: Double): String = "₹${inrDecimalFormat.format(value)}"

    fun formatSignedPercent(value: Double): String {
        val sign = if (value >= 0.0) "+" else "-"
        return "$sign${"%.2f".format(Locale.ENGLISH, abs(value))}%"
    }

    fun formatSignedCurrency(value: Double, isIndex: Boolean = false): String {
        val sign = if (value >= 0.0) "+" else "-"
        val prefix = if (isIndex) "" else "₹"
        return "$sign$prefix${inrDecimalFormat.format(abs(value))}"
    }

    fun formatCompactInr(value: Double?): String {
        if (value == null || value <= 0.0) return "—"
        return when {
            value >= 1e12 -> "₹${"%.2f".format(Locale.ENGLISH, value / 1e12)}T"
            value >= 1e9 -> "₹${"%.2f".format(Locale.ENGLISH, value / 1e7)} Cr"
            value >= 1e7 -> "₹${"%.2f".format(Locale.ENGLISH, value / 1e7)} Cr"
            value >= 1e5 -> "₹${"%.2f".format(Locale.ENGLISH, value / 1e5)} L"
            else -> formatInr(value)
        }
    }

    fun formatVolume(volume: Long): String {
        return when {
            volume >= 10_000_000L -> "${"%.2f".format(Locale.ENGLISH, volume / 10_000_000.0)}Cr"
            volume >= 100_000L -> "${"%.2f".format(Locale.ENGLISH, volume / 100_000.0)}L"
            volume >= 1_000L -> "${"%.1f".format(Locale.ENGLISH, volume / 1_000.0)}K"
            else -> volume.toString()
        }
    }

    fun formatQuantity(qty: Double): String {
        return if (qty % 1.0 == 0.0) {
            qty.toLong().toString()
        } else {
            "%.2f".format(Locale.ENGLISH, qty)
        }
    }

    fun formatCandleTimestamp(timestampSec: Long, isIntraday: Boolean): String {
        val pattern = if (isIntraday) "dd MMM HH:mm" else "dd MMM yyyy"
        return SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(timestampSec * 1000L))
    }
}
