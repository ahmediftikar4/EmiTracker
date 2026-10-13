package com.emitracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Formats rupee amounts with Indian digit grouping (1,23,45,678.90), independent of device locale. */
object Money {

    fun inr(value: Double, decimals: Int = 2, symbol: Boolean = true): String {
        val scaled = BigDecimal.valueOf(abs(value)).setScale(decimals, RoundingMode.HALF_UP)
        val plain = scaled.toPlainString()
        val whole = indianGroup(plain.substringBefore('.'))
        val fraction = if (decimals > 0) "." + plain.substringAfter('.') else ""
        val sign = if (value < 0 && scaled.signum() != 0) "-" else ""
        return sign + (if (symbol) "₹" else "") + whole + fraction
    }

    /** Whole rupees, no symbol; for dense tables. */
    fun compact(value: Double): String = inr(value, decimals = 0, symbol = false)

    /**
     * For schedule table cells: whole rupees, crores shortened so they fit a narrow column
     * (1,23,45,678 -> 1.23 Cr), and a dash for zero when [dashIfZero].
     */
    fun cell(value: Double, dashIfZero: Boolean = false): String = when {
        dashIfZero && abs(value) < 0.5 -> "–"
        abs(value) >= 1_00_00_000 -> BigDecimal.valueOf(value / 1_00_00_000).setScale(2, RoundingMode.HALF_UP).toPlainString() + " Cr"
        else -> compact(value)
    }

    fun percent(value: Double, decimals: Int = 2): String =
        BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros()
            .let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString() + "%"

    private fun indianGroup(digits: String): String {
        if (digits.length <= 3) return digits
        val head = digits.dropLast(3)
        val groups = head.reversed().chunked(2).map { it.reversed() }.reversed()
        return groups.joinToString(",") + "," + digits.takeLast(3)
    }
}

object Dates {
    private val day = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val month = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH)

    fun day(date: LocalDate): String = date.format(day)
    fun month(date: LocalDate): String = date.format(month)

    /** Indian financial year label, e.g. FY 2026-27 for any date from 1 Apr 2026 to 31 Mar 2027. */
    fun financialYear(date: LocalDate): String {
        val start = if (date.monthValue >= 4) date.year else date.year - 1
        return String.format(Locale.ENGLISH, "FY %d-%02d", start, (start + 1) % 100)
    }
}
