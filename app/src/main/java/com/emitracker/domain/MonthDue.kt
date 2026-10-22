package com.emitracker.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * What one person has to pay in a month: the EMIs of their loans that fall in it, EMIs from earlier
 * months still unpaid, and personal borrowings due back in it.
 */
data class MonthDue(
    val month: YearMonth,
    /** Every EMI due this month, paid or not, in loan order. */
    val emis: List<Pair<LoanPlan, Installment>>,
    /** Unpaid EMIs from before this month. */
    val overdue: List<Pair<LoanPlan, Installment>>,
    /** Borrowings with a due date in this month. */
    val borrowings: List<Borrowing>,
) {
    val unpaidEmis: List<Pair<LoanPlan, Installment>> get() = emis.filterNot { (plan, it) -> plan.isPaid(it) }

    /** EMIs still to pay: this month's unpaid ones plus anything overdue from earlier. */
    val emiToPay: Double get() = round2(unpaidEmis.sumOf { it.second.total } + overdue.sumOf { it.second.total })
    val borrowingsDue: Double get() = round2(borrowings.sumOf { it.amount })
    val total: Double get() = round2(emiToPay + borrowingsDue)
    val isEmpty: Boolean get() = emis.isEmpty() && overdue.isEmpty() && borrowings.isEmpty()
}

fun monthDue(plans: List<LoanPlan>, borrowings: List<Borrowing>, today: LocalDate): MonthDue {
    val month = YearMonth.from(today)
    val start = month.atDay(1)
    return MonthDue(
        month = month,
        emis = plans.flatMap { plan ->
            plan.installments.filter { YearMonth.from(it.dueDate) == month }.map { plan to it }
        },
        overdue = plans.flatMap { plan ->
            plan.installments.filter { it.dueDate.isBefore(start) && !plan.isPaid(it) }.map { plan to it }
        },
        borrowings = borrowings
            .filter { b -> b.dueDate?.let { YearMonth.from(it) == month } == true }
            .sortedWith(compareBy<Borrowing> { it.dueEpochDay }.thenBy { it.createdAt }),
    )
}
