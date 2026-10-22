package com.emitracker.ui.share

import com.emitracker.domain.InputMode
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShareContentTest {
    private val loan = Loan(
        id = "1", name = "iPhone 17", lender = "HDFC Credit Card", principal = 89_900.0, tenureMonths = 12,
        mode = InputMode.EMI, emi = 8_088.0, firstEmiEpochDay = LocalDate.of(2026, 6, 15).toEpochDay(),
        processingFee = 199.0, paidInstallments = setOf(1, 2, 3, 4),
    )
    private val plan = LoanCalculator.plan(loan)!!
    private val today = LocalDate.of(2026, 10, 13)

    @Test
    fun `defaults to the next unpaid EMI`() {
        assertEquals(5, shareInstallment(plan, null, today)!!.number)
        assertEquals(2, shareInstallment(plan, 2, today)!!.number)
        val closed = LoanCalculator.plan(loan.copy(paidInstallments = (1..12).toSet()))!!
        assertNull(shareInstallment(closed, null, today))
    }

    @Test
    fun `due labels count days and flag overdue or paid`() {
        val n5 = plan.installments[4] // due 15 Oct 2026
        assertEquals("Due 15 Oct 2026 · in 2 days", dueLabel(plan, n5, today))
        assertEquals("Due tomorrow (15 Oct 2026)", dueLabel(plan, n5, LocalDate.of(2026, 10, 14)))
        assertEquals("Due today (15 Oct 2026)", dueLabel(plan, n5, LocalDate.of(2026, 10, 15)))
        assertEquals("Overdue since 15 Oct 2026", dueLabel(plan, n5, LocalDate.of(2026, 10, 16)))
        assertEquals("Paid · was due 15 Jun 2026", dueLabel(plan, plan.installments[0], today))
    }

    @Test
    fun `breakdown lists only non-zero parts and adds up to the total`() {
        val first = breakdown(plan, plan.installments[0]).toMap()
        assertEquals(setOf("Principal", "Interest", "GST on interest (18%)", "Processing fee", "GST on processing fee"), first.keys)
        assertEquals(plan.installments[0].total, first.values.sum(), 0.001)
        assertFalse(breakdown(plan, plan.installments[4]).any { it.first == "Processing fee" })
    }

    @Test
    fun `total due now covers every overdue EMI plus the shared one`() {
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1)))!!   // #2-#4 overdue on 13 Oct
        val next = behind.installments[1]
        assertEquals(listOf(2, 3, 4), dueNow(behind, next, today).map { it.number })
        assertTrue(showTotalDueNow(behind, next, today))

        // Sharing an upcoming EMI while others are overdue: overdue ones + this one.
        val upcoming = behind.installments[4]
        assertEquals(listOf(2, 3, 4, 5), dueNow(behind, upcoming, today).map { it.number })

        // Sharing a paid EMI: only what is overdue.
        assertEquals(listOf(2, 3, 4), dueNow(behind, behind.installments[0], today).map { it.number })
        assertTrue(showTotalDueNow(behind, behind.installments[0], today))
    }

    @Test
    fun `sharing a future month includes the unpaid EMIs before it`() {
        // Nothing overdue on 13 Oct; #5 (15 Oct) unpaid, sharing #6 (15 Nov).
        val n6 = plan.installments[5]
        val due = dueNow(plan, n6, today)
        assertEquals(listOf(5, 6), due.map { it.number })
        assertTrue(showTotalDueNow(plan, n6, today))
        assertEquals("Total to pay by 15 Nov 2026", dueNowTitle(due, today))
    }

    @Test
    fun `an EMI due today counts as due now whichever EMI is shared`() {
        val dueDay = LocalDate.of(2026, 10, 15)                                   // #5 falls due today
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1, 2)))!!  // #3, #4 overdue
        val due = dueNow(behind, behind.installments[2], dueDay)
        assertEquals(listOf(3, 4, 5), due.map { it.number })
        assertEquals("Total due now", dueNowTitle(due, dueDay))
        // Same total whether the overdue #3 or the due-today #5 is shared.
        assertEquals(due, dueNow(behind, behind.installments[4], dueDay))
    }

    @Test
    fun `total due now is hidden when it would only repeat the shared EMI`() {
        val next = plan.installments[4]                      // nothing overdue, #5 upcoming
        assertEquals(listOf(5), dueNow(plan, next, today).map { it.number })
        assertFalse(showTotalDueNow(plan, next, today))

        val oneOverdue = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1, 2, 3)))!!  // only #4 overdue
        assertFalse(showTotalDueNow(oneOverdue, oneOverdue.installments[3], today))

        val closed = LoanCalculator.plan(loan.copy(paidInstallments = (1..12).toSet()))!!
        assertTrue(dueNow(closed, null, today).isEmpty())
        assertFalse(showTotalDueNow(closed, null, today))
    }

    @Test
    fun `caption is just the EMI number and the amount to pay`() {
        assertEquals("EMI 5 of 12 · ₹8,220.34 to pay", reminderText(plan, plan.installments[4], today))
    }

    @Test
    fun `caption amount includes overdue EMIs, matching the image total`() {
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1)))!!   // #2-#4 overdue
        val total = com.emitracker.domain.Money.inr(behind.installments.subList(1, 4).sumOf { it.total })
        assertEquals("EMI 2 of 12 · $total to pay", reminderText(behind, behind.installments[1], today))
    }

    @Test
    fun `closed loan caption`() {
        val closed = LoanCalculator.plan(loan.copy(paidInstallments = (1..12).toSet()))!!
        assertEquals("All 12 EMIs paid", reminderText(closed, null, today))
    }

    @Test
    fun `loan summary caption`() {
        assertEquals("iPhone 17 · loan summary · 4 of 12 EMIs paid", summaryText(plan, today))
    }
}
