package com.emitracker.ui.edit

import androidx.compose.runtime.saveable.Saver
import com.emitracker.domain.InputMode
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.Money
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.time.LocalDate

/** Raw text of the add/edit form. Kept as strings so half-typed numbers survive recomposition. */
@Serializable
data class LoanForm(
    val name: String = "",
    val lender: String = "",
    val principal: String = "",
    val tenure: String = "",
    val mode: InputMode = InputMode.RATE,
    val rate: String = "",
    val emi: String = "",
    val firstEmiEpochDay: Long,
    val gstOnInterest: Boolean = true,
    val gstRate: String = "18",
    val fee: String = "",
    val feeIsPercent: Boolean = false,
    val monthlyCharge: String = "",
    /** The person the loan is for; null keeps it unattached. */
    val personId: String? = null,
) {
    val firstEmiDate: LocalDate get() = LocalDate.ofEpochDay(firstEmiEpochDay)

    companion object {
        fun from(loan: Loan?, today: LocalDate): LoanForm = if (loan == null) {
            LoanForm(firstEmiEpochDay = today.plusMonths(1).toEpochDay())
        } else {
            LoanForm(
                name = loan.name,
                lender = loan.lender,
                principal = loan.principal.toInput(),
                tenure = loan.tenureMonths.toString(),
                mode = loan.mode,
                rate = if (loan.mode == InputMode.RATE) loan.annualRate.toInput() else "",
                emi = if (loan.mode == InputMode.EMI) loan.emi.toInput() else "",
                firstEmiEpochDay = loan.firstEmiEpochDay,
                gstOnInterest = loan.gstOnInterest,
                gstRate = loan.gstRate.toInput(),
                fee = loan.processingFee.toInputOrBlank(),
                feeIsPercent = loan.processingFeeIsPercent,
                monthlyCharge = loan.monthlyCharge.toInputOrBlank(),
                personId = loan.personId,
            )
        }

        val Saver: Saver<LoanForm, String> = Saver(
            save = { Json.encodeToString(serializer(), it) },
            restore = { Json.decodeFromString(serializer(), it) },
        )
    }
}

data class FormErrors(
    val name: String? = null,
    val principal: String? = null,
    val tenure: String? = null,
    val rate: String? = null,
    val emi: String? = null,
    val gstRate: String? = null,
    val fee: String? = null,
    val monthlyCharge: String? = null,
) {
    val any: Boolean
        get() = listOf(name, principal, tenure, rate, emi, gstRate, fee, monthlyCharge).any { it != null }
}

const val MAX_TENURE_MONTHS = 600

fun LoanForm.validate(): FormErrors {
    val p = principal.amount()
    val n = tenure.trim().toIntOrNull()
    val principalOk = p != null && p > 0
    val tenureOk = n != null && n in 1..MAX_TENURE_MONTHS

    val emiError = if (mode != InputMode.EMI) null else {
        val e = emi.amount()
        when {
            e == null || e <= 0 -> "Enter your monthly EMI"
            principalOk && tenureOk && LoanCalculator.annualRateFor(p, e, n) == null ->
                "Too low: $n × EMI is less than ${Money.inr(p, decimals = 0)}"
            else -> null
        }
    }

    return FormErrors(
        name = if (name.isBlank()) "Give the loan a name" else null,
        principal = if (!principalOk) "Enter the loan amount" else null,
        tenure = if (!tenureOk) "Enter months (1–$MAX_TENURE_MONTHS)" else null,
        rate = if (mode == InputMode.RATE && rate.amount()?.takeIf { it in 0.0..100.0 } == null) {
            "Enter a rate between 0 and 100"
        } else null,
        emi = emiError,
        gstRate = if (gstRate.amount()?.takeIf { it in 0.0..100.0 } == null) "Enter 0–100" else null,
        fee = fee.optionalAmount().let { f ->
            when {
                f == null || f < 0 -> "Enter a valid fee"
                feeIsPercent && f > 100 -> "Enter 0–100%"
                else -> null
            }
        },
        monthlyCharge = if ((monthlyCharge.optionalAmount() ?: -1.0) < 0) "Enter a valid amount" else null,
    )
}

/**
 * Builds the loan described by the form, or null if anything is invalid.
 * [requireName] is off for the live preview so totals show before a name is typed.
 */
fun LoanForm.toLoan(id: String, createdAt: Long, requireName: Boolean = true): Loan? {
    val errors = validate()
    if (errors.copy(name = if (requireName) errors.name else null).any) return null
    return Loan(
        id = id,
        name = name.trim(),
        lender = lender.trim(),
        principal = principal.amount()!!,
        tenureMonths = tenure.trim().toInt(),
        mode = mode,
        annualRate = if (mode == InputMode.RATE) rate.amount()!! else 0.0,
        emi = if (mode == InputMode.EMI) emi.amount()!! else 0.0,
        firstEmiEpochDay = firstEmiEpochDay,
        gstOnInterest = gstOnInterest,
        gstRate = gstRate.amount()!!,
        processingFee = fee.optionalAmount()!!,
        processingFeeIsPercent = feeIsPercent,
        monthlyCharge = monthlyCharge.optionalAmount()!!,
        createdAt = createdAt,
        personId = personId,
    )
}

private fun String.amount(): Double? = trim().replace(",", "").toDoubleOrNull()

/** Blank optional fields count as zero. */
private fun String.optionalAmount(): Double? = if (isBlank()) 0.0 else amount()

internal fun Double.toInput(): String =
    BigDecimal.valueOf(this).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()

private fun Double.toInputOrBlank(): String = if (this == 0.0) "" else toInput()
