package com.emitracker.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MonthDueTest {
    private val today = LocalDate.of(2026, 10, 22)

    /** Six monthly EMIs from 5 Aug 2026: Aug and Sep are before October, Oct is this month. */
    private fun plan(paid: Set<Int> = emptySet()) = LoanCalculator.plan(
        Loan(
            id = "l", name = "Phone", principal = 60_000.0, tenureMonths = 6, mode = InputMode.RATE,
            annualRate = 14.0, firstEmiEpochDay = LocalDate.of(2026, 8, 5).toEpochDay(), paidInstallments = paid,
        ),
    )!!

    private fun borrowing(id: String, amount: Double, due: LocalDate?) =
        Borrowing(id, "B$id", LocalDate.of(2026, 9, 1).toEpochDay(), amount, dueEpochDay = due?.toEpochDay())

    @Test
    fun `adds this month's EMI and only the borrowings due this month`() {
        val plan = plan(paid = setOf(1, 2))
        val due = monthDue(
            listOf(plan),
            listOf(
                borrowing("a", 2_000.0, LocalDate.of(2026, 10, 30)),
                borrowing("b", 500.0, LocalDate.of(2026, 10, 1)),
                borrowing("c", 9_000.0, LocalDate.of(2026, 11, 1)),
                borrowing("d", 7_000.0, null),
            ),
            today,
        )
        val october = plan.installments[2]
        assertEquals(listOf(3), due.emis.map { it.second.number })
        assertTrue(due.overdue.isEmpty())
        // Sorted by due date.
        assertEquals(listOf("b", "a"), due.borrowings.map { it.id })
        assertEquals(october.total, due.emiToPay, 0.001)
        assertEquals(2_500.0, due.borrowingsDue, 0.001)
        assertEquals(october.total + 2_500.0, due.total, 0.01)
    }

    @Test
    fun `paid EMIs drop out of the total and earlier unpaid ones are added`() {
        val plan = plan(paid = setOf(1, 3))
        val due = monthDue(listOf(plan), emptyList(), today)
        assertEquals(listOf(2), due.overdue.map { it.second.number })
        assertTrue(due.unpaidEmis.isEmpty())
        assertEquals(plan.installments[1].total, due.total, 0.001)
    }

    @Test
    fun `borrowings saved before due dates existed have none`() {
        val json = Json { ignoreUnknownKeys = true }
        val person = json.decodeFromString<Person>(
            """{"id":"1","name":"Asha","borrowings":[{"id":"a","name":"Rent","epochDay":20000,"amount":100.0}]}""",
        )
        assertNull(person.borrowings.single().dueDate)
        assertTrue(monthDue(emptyList(), person.borrowings, today).isEmpty)
    }

    @Test
    fun `paid other dues drop out of the totals and earlier unpaid ones are added`() {
        val person = Person("1", "Asha")
            .withBorrowing(borrowing("a", 2_000.0, LocalDate.of(2026, 10, 30)))
            .withBorrowing(borrowing("b", 500.0, LocalDate.of(2026, 10, 1)))
            .withBorrowing(borrowing("old", 300.0, LocalDate.of(2026, 9, 10)))
            .withBorrowing(borrowing("oldPaid", 900.0, LocalDate.of(2026, 8, 10)))
            .withBorrowingPaid("b", today)
            .withBorrowingPaid("oldPaid", LocalDate.of(2026, 8, 12))
        assertEquals(2_300.0, person.borrowedTotal, 0.001)
        assertEquals(3_700.0, person.borrowingsTotal, 0.001)

        val due = monthDue(emptyList(), person.borrowings, today)
        // October's two are both listed; the paid one is not counted.
        assertEquals(listOf("b", "a"), due.borrowings.map { it.id })
        assertEquals(listOf("old"), due.overdueBorrowings.map { it.id })
        assertEquals(2_300.0, due.total, 0.001)

        val unpaidAgain = monthDue(emptyList(), person.withBorrowingPaid("b", null).borrowings, today)
        assertEquals(2_800.0, unpaidAgain.total, 0.001)
    }
}
