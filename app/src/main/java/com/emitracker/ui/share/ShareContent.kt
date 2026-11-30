package com.emitracker.ui.share

import com.emitracker.domain.Dates
import com.emitracker.domain.Installment
import com.emitracker.domain.InstallmentStatus
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.ui.components.numbersLabel
import com.emitracker.ui.components.plural
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The EMI a share is about: the one asked for, otherwise the next unpaid one (null once the loan is closed). */
fun shareInstallment(plan: LoanPlan, number: Int?, today: LocalDate): Installment? =
    number?.let { n -> plan.installments.firstOrNull { it.number == n } } ?: plan.progress(today).next

/** "Due today", "Due tomorrow", "Due 15 Oct 2026 · in 2 days", "Overdue since 15 Jul 2026", "Paid · was due …". */
fun dueLabel(plan: LoanPlan, installment: Installment, today: LocalDate): String {
    val day = Dates.day(installment.dueDate)
    return when (plan.status(installment, today)) {
        InstallmentStatus.PAID -> "Paid · was due $day"
        InstallmentStatus.OVERDUE -> "Overdue since $day"
        InstallmentStatus.UPCOMING -> when (val days = ChronoUnit.DAYS.between(today, installment.dueDate)) {
            0L -> "Due today ($day)"
            1L -> "Due tomorrow ($day)"
            else -> "Due $day · in $days days"
        }
    }
}

/** Overdue EMIs other than [installment], for the "also overdue" warning. */
fun otherOverdue(plan: LoanPlan, installment: Installment?, today: LocalDate): List<Installment> =
    plan.progress(today).overdue.filter { it.number != installment?.number }

/**
 * What has to be paid to be fully up to date when [installment] is shared: every unpaid EMI up to
 * and including it, plus any other unpaid EMI already due (on or before [today]). Empty when nothing
 * is owed.
 */
fun dueNow(plan: LoanPlan, installment: Installment?, today: LocalDate): List<Installment> {
    val upTo = installment?.number ?: 0
    return plan.installments.filter { !plan.isPaid(it) && (it.number <= upTo || !it.dueDate.isAfter(today)) }
}

/**
 * "Total due now" when everything in [due] is already due; otherwise it includes an EMI that falls
 * due later, so name the date instead: "Total to pay by 15 Oct 2026".
 */
fun dueNowTitle(due: List<Installment>, today: LocalDate): String {
    val last = due.maxOfOrNull { it.dueDate } ?: return "Total due now"
    return if (last.isAfter(today)) "Total to pay by ${Dates.day(last)}" else "Total due now"
}

/**
 * The "Total due now" line is only worth showing when it adds something, i.e. when more than the
 * shared EMI is owed (or the shared EMI is paid but others are overdue).
 */
fun showTotalDueNow(plan: LoanPlan, installment: Installment?, today: LocalDate): Boolean {
    val due = dueNow(plan, installment, today)
    return due.isNotEmpty() && due.map { it.number } != listOfNotNull(installment?.number)
}

/** Breakdown parts of one EMI that are non-zero, as (label, amount). */
fun breakdown(plan: LoanPlan, installment: Installment): List<Pair<String, Double>> = buildList {
    add("Principal" to installment.principal)
    add("Interest" to installment.interest)
    if (installment.interestGst > 0) add("GST on interest (${Money.percent(plan.loan.gstRate)})" to installment.interestGst)
    if (installment.fee > 0) add("Processing fee" to installment.fee)
    if (installment.feeGst > 0) add("GST on processing fee" to installment.feeGst)
    if (installment.otherCharge > 0) add("Other charges" to installment.otherCharge)
}

/**
 * Short caption sent with the image: which EMI it is and what to pay. Everything else is in the
 * image itself. When earlier EMIs are also owed, the amount is the total to pay now (the same figure
 * as the image's "Total due now" box), so the text and the image never disagree.
 */
fun reminderText(plan: LoanPlan, installment: Installment?, today: LocalDate): String {
    val count = plan.installments.size
    if (installment == null) return "All $count EMIs paid"
    val amount = if (showTotalDueNow(plan, installment, today)) {
        dueNow(plan, installment, today).sumOf(plan::leftToPay)
    } else {
        plan.leftToPay(installment).takeIf { !plan.isPaid(installment) } ?: installment.total
    }
    return "EMI ${installment.number} of $count · ${Money.inr(amount)} to pay"
}

/** Short caption for the loan-summary image: which loan and how far along it is. */
fun summaryText(plan: LoanPlan, today: LocalDate): String {
    val progress = plan.progress(today)
    return "${plan.loan.name} · loan summary · ${progress.paidCount} of ${progress.totalCount} EMIs paid"
}
