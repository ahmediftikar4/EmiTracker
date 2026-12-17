package com.emitracker.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * What one person has to pay in a month: the EMIs of their loans that fall in it, EMIs from earlier
 * months still unpaid, other dues (personal borrowings) due in it, and unpaid ones from earlier months.
 */
data class MonthDue(
    val month: YearMonth,
    /** Every EMI due this month, paid or not, in loan order. */
    val emis: List<Pair<LoanPlan, Installment>>,
    /** Unpaid EMIs from before this month. */
    val overdue: List<Pair<LoanPlan, Installment>>,
    /** Borrowings with a due date in this month, paid or not. */
    val borrowings: List<Borrowing>,
    /** Unpaid borrowings that were due before this month. */
    val overdueBorrowings: List<Borrowing> = emptyList(),
) {
    val unpaidEmis: List<Pair<LoanPlan, Installment>> get() = emis.filterNot { (plan, it) -> plan.isPaid(it) }

    /** EMIs still to pay: this month's unpaid ones plus anything overdue from earlier. */
    val emiToPay: Double get() =
        round2(unpaidEmis.sumOf { (plan, it) -> plan.leftToPay(it) } + overdue.sumOf { (plan, it) -> plan.leftToPay(it) })
    val unpaidBorrowings: List<Borrowing> get() = borrowings.filterNot { it.isPaid }

    /** Other dues still to pay: this month's unpaid ones plus unpaid ones from earlier months. */
    val borrowingsDue: Double get() = round2(unpaidBorrowings.sumOf { it.leftToPay } + overdueBorrowings.sumOf { it.leftToPay })
    val total: Double get() = round2(emiToPay + borrowingsDue)
    val hasBorrowings: Boolean get() = borrowings.isNotEmpty() || overdueBorrowings.isNotEmpty()
    val isEmpty: Boolean get() = emis.isEmpty() && overdue.isEmpty() && !hasBorrowings
}

fun monthDue(plans: List<LoanPlan>, borrowings: List<Borrowing>, today: LocalDate): MonthDue {
    val month = YearMonth.from(today)
    val start = month.atDay(1)
    // Only what they owe you is theirs to pay; what you owe them is tracked separately.
    val theirs = borrowings.filterNot { it.owedByMe }
    return MonthDue(
        month = month,
        emis = plans.flatMap { plan ->
            plan.installments.filter { YearMonth.from(it.dueDate) == month }.map { plan to it }
        },
        overdue = plans.flatMap { plan ->
            plan.installments.filter { it.dueDate.isBefore(start) && !plan.isPaid(it) }.map { plan to it }
        },
        borrowings = theirs
            .filter { b -> b.dueDate?.let { YearMonth.from(it) == month } == true }
            .sortedWith(byDueDate),
        overdueBorrowings = theirs
            .filter { b -> !b.isPaid && b.dueDate?.isBefore(start) == true }
            .sortedWith(byDueDate),
    )
}

private val byDueDate = compareBy<Borrowing> { it.dueEpochDay }.thenBy { it.createdAt }
