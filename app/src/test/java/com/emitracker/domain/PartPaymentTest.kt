package com.emitracker.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PartPaymentTest {
    private val today = LocalDate.of(2026, 11, 30)

    /** Six EMIs from 5 Oct 2026: #1 (Oct) and #2 (Nov) are overdue on [today]. */
    private val loan = Loan(
        id = "l", name = "Bike Loan", principal = 60_000.0, tenureMonths = 6, mode = InputMode.RATE,
        annualRate = 12.0, firstEmiEpochDay = LocalDate.of(2026, 10, 5).toEpochDay(), paidInstallments = emptySet(),
    )
    private fun plan(l: Loan = loan) = LoanCalculator.plan(l)!!

    @Test
    fun `a part payment lowers what is left without marking the EMI paid`() {
        val emi1 = plan().installments[0]
        val l = loan.withPartPayment(1, emi1.total, 4_000.0, today, " Cash ")
        val p = plan(l)
        assertFalse(p.isPaid(emi1))
        assertEquals(4_000.0, p.partPaid(emi1), 0.001)
        assertEquals(emi1.total - 4_000.0, p.leftToPay(emi1), 0.01)
        assertEquals("Cash", l.partPayments.getValue(1).single().note)

        val progress = p.progress(today)
        assertEquals(plan().progress(today).remainingPayable - 4_000.0, progress.remainingPayable, 0.01)
        assertEquals(plan().progress(today).overdueAmount - 4_000.0, progress.overdueAmount, 0.01)
        // The schedule itself is untouched: principal only drops once an EMI is fully paid.
        assertEquals(plan().progress(today).outstandingPrincipal, progress.outstandingPrincipal, 0.001)
        assertEquals(0, progress.paidCount)
    }

    @Test
    fun `part payments that add up to the EMI mark it paid and keep the history`() {
        val emi1 = plan().installments[0]
        val l = loan
            .withPartPayment(1, emi1.total, 4_000.0, today)
            .withPartPayment(1, emi1.total, emi1.total - 4_000.0, today, "UPI")
        val p = plan(l)
        assertTrue(p.isPaid(emi1))
        assertEquals(0.0, p.leftToPay(emi1), 0.0)
        assertEquals(2, l.partPayments.getValue(1).size)
        assertEquals("UPI", l.paidNotes[1])
    }

    @Test
    fun `marking unpaid clears part payments`() {
        val emi1 = plan().installments[0]
        val l = loan.withPartPayment(1, emi1.total, 4_000.0, today).withPaid(setOf(1), paid = false)
        assertTrue(l.partPayments.isEmpty())
        assertEquals(emi1.total, plan(l).leftToPay(emi1), 0.001)
    }

    @Test
    fun `month totals count only what is left`() {
        val emi2 = plan().installments[1]
        val l = loan.withPartPayment(2, emi2.total, 1_000.0, today)
        val due = monthDue(listOf(plan(l)), emptyList(), today)
        // November's EMI less the part payment, plus October's overdue EMI in full.
        assertEquals(round2(emi2.total - 1_000.0 + plan().installments[0].total), due.emiToPay, 0.01)
    }

    @Test
    fun `other dues take part payments, settle when covered and clear when unpaid`() {
        val day = today.toEpochDay()
        var person = Person("1", "Asha").withBorrowing(Borrowing("a", "Rent", day, 10_000.0, dueEpochDay = day))
        person = person.withBorrowingPartPayment("a", 3_000.0, today, "Cash")
        var b = person.borrowings.single()
        assertFalse(b.isPaid)
        assertEquals(7_000.0, b.leftToPay, 0.001)
        assertEquals(7_000.0, person.borrowedTotal, 0.001)
        assertEquals(7_000.0, monthDue(emptyList(), person.borrowings, today).borrowingsDue, 0.001)

        val settled = person.withBorrowingPartPayment("a", 7_000.0, today, "UPI").borrowings.single()
        assertTrue(settled.isPaid)
        assertEquals("UPI", settled.paidNote)
        assertEquals(0.0, settled.leftToPay, 0.0)

        b = person.withBorrowingPaid("a", null).borrowings.single()
        assertTrue(b.partPayments.isEmpty())
        assertEquals(10_000.0, b.leftToPay, 0.001)
    }

    @Test
    fun `data saved before part payments existed loads with none`() {
        val json = Json { ignoreUnknownKeys = true }
        val person = json.decodeFromString<Person>(
            """{"id":"1","name":"Asha","borrowings":[{"id":"a","name":"Rent","epochDay":20000,"amount":100.0}]}""",
        )
        assertTrue(person.borrowings.single().partPayments.isEmpty())
        assertEquals(100.0, person.borrowedTotal, 0.0)
    }
}
