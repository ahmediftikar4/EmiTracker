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
    /** Part payments towards EMIs not yet fully paid (kept as history once they are), by EMI number. */
    val partPayments: Map<Int, List<PartPayment>> = emptyMap(),
) {
    val firstEmiDate: LocalDate get() = LocalDate.ofEpochDay(firstEmiEpochDay)
}

/** Some of what was owed, paid on one day, with an optional comment ("Paid in cash"). */
@Serializable
data class PartPayment(
    val amount: Double,
    /** The day it was paid, as [LocalDate.toEpochDay]. */
    val epochDay: Long,
    val note: String? = null,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
}

/** Within a paisa: part payments that add up to the amount owed settle it. */
internal fun settles(paid: Double, owed: Double) = paid >= owed - 0.005

/**
 * This loan with EMIs [numbers] marked paid or unpaid. A [note] given when marking paid is kept for
 * each of them (a blank one leaves any earlier notes alone); marking unpaid drops their notes and
 * any part payments.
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
        partPayments = if (paid) partPayments else partPayments - numbers,
    )
}

/**
 * This loan with a part payment of [amount] towards EMI [number] (whose full amount is [emiTotal]).
 * Once the part payments add up to [emiTotal] the EMI is marked paid.
 */
fun Loan.withPartPayment(number: Int, emiTotal: Double, amount: Double, paidOn: LocalDate, note: String? = null): Loan {
    val payment = PartPayment(round2(amount), paidOn.toEpochDay(), note?.trim()?.ifEmpty { null })
    val payments = partPayments[number].orEmpty() + payment
    val updated = copy(partPayments = partPayments + (number to payments))
    // The payment that settles it gives the EMI its paid comment, as marking it paid in full would.
    return if (settles(payments.sumOf { it.amount }, emiTotal)) updated.withPaid(setOf(number), paid = true, note) else updated
}
