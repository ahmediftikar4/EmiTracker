package com.emitracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.pow

/** One row of the month-wise schedule. All amounts are in rupees, rounded to paise. */
data class Installment(
    val number: Int,
    val dueDate: LocalDate,
    /** Principal + interest. */
    val emi: Double,
    val principal: Double,
    val interest: Double,
    val interestGst: Double,
    /** Processing fee and its GST; only non-zero on the first installment. */
    val fee: Double,
    val feeGst: Double,
    val otherCharge: Double,
    /** Outstanding principal after this installment is paid. */
    val balance: Double,
) {
    val gst: Double get() = round2(interestGst + feeGst)
    val charges: Double get() = round2(fee + otherCharge)
    val total: Double get() = round2(emi + gst + charges)
}

enum class InstallmentStatus { PAID, OVERDUE, UPCOMING }

/** Where a loan stands on a given day, based on the EMIs the user has marked as paid. */
data class LoanProgress(
    val paidCount: Int,
    val totalCount: Int,
    /** The earliest unpaid EMI (it may already be overdue). */
    val next: Installment?,
    /** Unpaid EMIs whose due date has passed. */
    val overdue: List<Installment>,
    val outstandingPrincipal: Double,
    /** Everything still to pay, net of part payments. */
    val remainingPayable: Double,
    /** What is left to pay on the overdue EMIs, net of part payments. */
    val overdueAmount: Double,
) {
    val isClosed: Boolean get() = paidCount >= totalCount
    val fraction: Float get() = if (totalCount == 0) 1f else paidCount.toFloat() / totalCount
}

data class LoanPlan(
    val loan: Loan,
    /** EMI used for the schedule (calculated in RATE mode, as entered in EMI mode). */
    val emi: Double,
    /** Annual rate used for the schedule (as entered in RATE mode, solved in EMI mode). */
    val annualRate: Double,
    val processingFee: Double,
    val processingFeeGst: Double,
    val installments: List<Installment>,
) {
    val totalPrincipal: Double = round2(installments.sumOf { it.principal })
    val totalInterest: Double = round2(installments.sumOf { it.interest })
    val totalInterestGst: Double = round2(installments.sumOf { it.interestGst })
    val totalOtherCharges: Double = round2(installments.sumOf { it.otherCharge })
    val totalGst: Double = round2(totalInterestGst + processingFeeGst)
    val totalPayable: Double = round2(installments.sumOf { it.total })
    val totalCost: Double = round2(totalPayable - totalPrincipal)
    val lastEmiDate: LocalDate? = installments.lastOrNull()?.dueDate

    /**
     * Annualised cost of the loan once GST, the processing fee and monthly charges are included
     * (the IRR of the actual cash flows). Comparable to the quoted ROI.
     */
    val effectiveAnnualRate: Double by lazy {
        LoanCalculator.effectiveAnnualRate(loan.principal, installments.map { it.total })
    }

    fun isPaid(installment: Installment): Boolean =
        installment.number in loan.paidInstallments.orEmpty()

    /** Part payments made towards [installment] (none once it is fully paid in one go). */
    fun partPayments(installment: Installment): List<PartPayment> = loan.partPayments[installment.number].orEmpty()

    /** How much of [installment] has been paid in parts. */
    fun partPaid(installment: Installment): Double = round2(partPayments(installment).sumOf { it.amount })

    /** What is still to pay on [installment]: nothing once paid, otherwise its total less any part payments. */
    fun leftToPay(installment: Installment): Double =
        if (isPaid(installment)) 0.0 else round2((installment.total - partPaid(installment)).coerceAtLeast(0.0))

    fun status(installment: Installment, today: LocalDate): InstallmentStatus = when {
        isPaid(installment) -> InstallmentStatus.PAID
        installment.dueDate.isBefore(today) -> InstallmentStatus.OVERDUE
        else -> InstallmentStatus.UPCOMING
    }

    fun progress(today: LocalDate): LoanProgress {
        val (paid, unpaid) = installments.partition(::isPaid)
        val overdue = unpaid.filter { it.dueDate.isBefore(today) }
        return LoanProgress(
            paidCount = paid.size,
            totalCount = installments.size,
            next = unpaid.firstOrNull(),
            overdue = overdue,
            // EMIs can be marked in any order, so subtract exactly the principal that has been paid.
            outstandingPrincipal = round2(totalPrincipal - paid.sumOf { it.principal }),
            remainingPayable = round2(unpaid.sumOf(::leftToPay)),
            overdueAmount = round2(overdue.sumOf(::leftToPay)),
        )
    }

    /** Numbers of the EMIs due before [today], e.g. to pre-mark a loan that started in the past. */
    fun dueBefore(today: LocalDate): Set<Int> =
        installments.filter { it.dueDate.isBefore(today) }.map { it.number }.toSet()

    /** Unpaid EMIs that come before [installment]; offered when marking it paid. */
    fun unpaidBefore(installment: Installment): List<Installment> =
        installments.filter { it.number < installment.number && !isPaid(it) }
}

object LoanCalculator {

    /** Standard reducing-balance EMI: P·r·(1+r)^n / ((1+r)^n − 1), rounded to paise. */
    fun emiFor(principal: Double, annualRatePercent: Double, months: Int): Double {
        require(months > 0) { "Tenure must be at least 1 month" }
        val r = annualRatePercent / 1200.0
        if (r == 0.0) return round2(principal / months)
        val f = (1 + r).pow(months)
        return round2(principal * r * f / (f - 1))
    }

    /**
     * Back-calculates the annual rate (percent) from a known EMI. Returns null if the EMI can't
     * repay the principal in [months] (i.e. it would need a negative rate).
     */
    fun annualRateFor(principal: Double, emi: Double, months: Int): Double? {
        if (months <= 0 || principal <= 0 || emi <= 0) return null
        val paid = emi * months
        // Allow a paisa per month of slack for rounding on zero-interest EMIs.
        if (paid < principal - 0.01 * months) return null
        if (paid <= principal) return 0.0

        fun emiAt(r: Double): Double {
            val f = (1 + r).pow(months)
            return principal * r * f / (f - 1)
        }

        var lo = 0.0
        var hi = 0.01
        while (emiAt(hi) < emi && hi < 100) hi *= 2
        repeat(200) {
            val mid = (lo + hi) / 2
            if (emiAt(mid) < emi) lo = mid else hi = mid
        }
        return (lo + hi) / 2 * 1200
    }

    /** IRR of [payments] (one per month, starting a month after disbursal), annualised as a percent. */
    fun effectiveAnnualRate(principal: Double, payments: List<Double>): Double {
        if (principal <= 0 || payments.isEmpty() || payments.sum() <= principal) return 0.0

        fun presentValue(r: Double): Double {
            var pv = 0.0
            var discount = 1.0
            for (p in payments) {
                discount /= (1 + r)
                pv += p * discount
            }
            return pv
        }

        var lo = 0.0
        var hi = 0.01
        while (presentValue(hi) > principal && hi < 100) hi *= 2
        repeat(200) {
            val mid = (lo + hi) / 2
            if (presentValue(mid) > principal) lo = mid else hi = mid
        }
        return (lo + hi) / 2 * 1200
    }

    fun processingFeeAmount(loan: Loan): Double =
        round2(if (loan.processingFeeIsPercent) loan.principal * loan.processingFee / 100 else loan.processingFee)

    /** Builds the full month-wise plan, or returns null if the inputs can't form a valid loan. */
    fun plan(loan: Loan): LoanPlan? {
        val n = loan.tenureMonths
        if (loan.principal <= 0 || n <= 0) return null

        val (emi, annualRate) = when (loan.mode) {
            InputMode.RATE -> {
                if (loan.annualRate < 0) return null
                emiFor(loan.principal, loan.annualRate, n) to loan.annualRate
            }
            InputMode.EMI -> {
                val rate = annualRateFor(loan.principal, loan.emi, n) ?: return null
                round2(loan.emi) to rate
            }
        }

        val r = annualRate / 1200.0
        val gstFraction = loan.gstRate / 100.0
        val fee = processingFeeAmount(loan)
        val feeGst = round2(fee * gstFraction)

        val installments = ArrayList<Installment>(n)
        var balance = round2(loan.principal)
        for (i in 1..n) {
            val interest = round2(balance * r)
            var principalPart = round2(emi - interest)
            // The last installment (or an early payoff caused by rounding) clears whatever is left.
            if (i == n || principalPart > balance) principalPart = balance
            balance = round2(balance - principalPart)

            installments += Installment(
                number = i,
                dueDate = loan.firstEmiDate.plusMonths((i - 1).toLong()),
                emi = round2(principalPart + interest),
                principal = principalPart,
                interest = interest,
                interestGst = if (loan.gstOnInterest) round2(interest * gstFraction) else 0.0,
                fee = if (i == 1) fee else 0.0,
                feeGst = if (i == 1) feeGst else 0.0,
                otherCharge = round2(loan.monthlyCharge),
                balance = balance,
            )
            if (balance == 0.0) break
        }

        return LoanPlan(
            loan = loan,
            emi = emi,
            annualRate = annualRate,
            processingFee = fee,
            processingFeeGst = feeGst,
            installments = installments,
        )
    }
}

fun round2(value: Double): Double =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
