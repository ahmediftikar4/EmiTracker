package com.emitracker.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** What the user typed in alongside the loan amount and tenure. */
enum class InputMode {
    /** Annual interest rate is known; the EMI is calculated. */
    RATE,

    /** Monthly EMI is known (e.g. from a bank / card statement); the rate is back-calculated. */
    EMI,
}

/**
 * A loan exactly as the user entered it. Everything else (EMI, rate, schedule, totals)
 * is derived by [LoanCalculator] so editing a loan always recalculates cleanly.
 */
@Serializable
data class Loan(
    val id: String,
    val name: String,
    val lender: String = "",
    val principal: Double,
    val tenureMonths: Int,
    val mode: InputMode,
    /** Annual rate in percent; used when [mode] is [InputMode.RATE]. */
    val annualRate: Double = 0.0,
    /** Monthly EMI (principal + interest, excluding GST); used when [mode] is [InputMode.EMI]. */
    val emi: Double = 0.0,
    /** Due date of the first EMI, stored as [LocalDate.toEpochDay]. */
    val firstEmiEpochDay: Long,
    /** Charge GST on the interest part of every EMI (typical for credit-card EMIs). */
    val gstOnInterest: Boolean = true,
    /** GST rate in percent, applied to interest (if enabled) and the processing fee. */
    val gstRate: Double = 18.0,
    /** Processing fee: a rupee amount, or a percent of the principal if [processingFeeIsPercent]. */
    val processingFee: Double = 0.0,
    val processingFeeIsPercent: Boolean = false,
    /** Any fixed extra amount paid every month (insurance, convenience fee, ...). */
    val monthlyCharge: Double = 0.0,
    val createdAt: Long = 0L,
    /**
     * EMI numbers the user has marked as paid. null only for loans saved before manual
     * tracking existed; the repository converts those when it loads them.
     */
    val paidInstallments: Set<Int>? = null,
    /** The person this loan is for ([Person.id]); null when it isn't attached to anyone. */
    val personId: String? = null,
    /** Optional comments on paid EMIs ("Paid in cash"), by EMI number. */
    val paidNotes: Map<Int, String> = emptyMap(),
) {
    val firstEmiDate: LocalDate get() = LocalDate.ofEpochDay(firstEmiEpochDay)
}

/**
 * This loan with EMIs [numbers] marked paid or unpaid. A [note] given when marking paid is kept for
 * each of them (a blank one leaves any earlier notes alone); marking unpaid drops their notes.
 */
fun Loan.withPaid(numbers: Set<Int>, paid: Boolean, note: String? = null): Loan {
    val current = paidInstallments.orEmpty()
    val cleanNote = note?.trim().orEmpty()
    return copy(
        paidInstallments = (if (paid) current + numbers else current - numbers).toSortedSet(),
        paidNotes = when {
            !paid -> paidNotes - numbers
            cleanNote.isNotEmpty() -> paidNotes + numbers.associateWith { cleanNote }
            else -> paidNotes
        },
    )
}
