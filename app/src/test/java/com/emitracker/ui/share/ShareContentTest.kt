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
    fun `caption carries the key numbers`() {
        val text = reminderText(plan, plan.installments[4], today)
        assertEquals(
            """
            EMI reminder: iPhone 17 (HDFC Credit Card)
            EMI 5 of 12: ₹8,220.34 · Due 15 Oct 2026 · in 2 days
            (Principal ₹7,352.76 + Interest ₹735.24 + GST on interest ₹132.34)
            Loan ₹89,900 · outstanding ₹61,349 · 4 of 12 EMIs paid
            — via EMI Tracker by ifSite · ifsite.in
            """.trimIndent(),
            text,
        )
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
        assertFalse(reminderText(plan, next, today).contains("Total due now"))

        val oneOverdue = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1, 2, 3)))!!  // only #4 overdue
        assertFalse(showTotalDueNow(oneOverdue, oneOverdue.installments[3], today))

        val closed = LoanCalculator.plan(loan.copy(paidInstallments = (1..12).toSet()))!!
        assertTrue(dueNow(closed, null, today).isEmpty())
        assertFalse(showTotalDueNow(closed, null, today))
    }

    @Test
    fun `caption includes total due now when several EMIs are owed`() {
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1)))!!
        val text = reminderText(behind, behind.installments[1], today)
        val total = com.emitracker.domain.Money.inr(behind.installments.subList(1, 4).sumOf { it.total })
        assertTrue(text, text.contains("Total due now: $total (3 EMIs: #2–#4)"))
    }

    @Test
    fun `caption for a future month names the pay-by date`() {
        val n6 = plan.installments[5]
        val total = com.emitracker.domain.Money.inr(plan.installments.subList(4, 6).sumOf { it.total })
        assertEquals(
            """
            EMI reminder: iPhone 17 (HDFC Credit Card)
            EMI 6 of 12: ${com.emitracker.domain.Money.inr(n6.total)} · Due 15 Nov 2026 · in 33 days
            (Principal ${com.emitracker.domain.Money.inr(n6.principal)} + Interest ${com.emitracker.domain.Money.inr(n6.interest)} + GST on interest ${com.emitracker.domain.Money.inr(n6.interestGst)})
            Total to pay by 15 Nov 2026: $total (2 EMIs: #5–#6)
            Loan ₹89,900 · outstanding ₹61,349 · 4 of 12 EMIs paid
            — via EMI Tracker by ifSite · ifsite.in
            """.trimIndent(),
            reminderText(plan, n6, today),
        )
    }

    @Test
    fun `closed loan caption`() {
        val closed = LoanCalculator.plan(loan.copy(paidInstallments = (1..12).toSet()))!!
        assertEquals(
            """
            EMI reminder: iPhone 17 (HDFC Credit Card)
            All 12 EMIs are paid. The loan is closed.
            — via EMI Tracker by ifSite · ifsite.in
            """.trimIndent(),
            reminderText(closed, null, today),
        )
    }

    @Test
    fun `sharing a paid EMI lists the overdue ones once, as the total`() {
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1)))!!   // #2-#4 overdue
        val text = reminderText(behind, behind.installments[0], today)
        val total = com.emitracker.domain.Money.inr(behind.installments.subList(1, 4).sumOf { it.total })
        assertFalse(text, text.contains("Also overdue"))
        assertTrue(text, text.contains("Total due now: $total (3 EMIs: #2–#4)"))
        assertEquals(1, Regex(Regex.escape(total)).findAll(text).count())
    }

    @Test
    fun `caption warns about other overdue EMIs`() {
        val behind = LoanCalculator.plan(loan.copy(paidInstallments = setOf(1)))!!
        val text = reminderText(behind, behind.installments[4], today)
        val overdueTotal = com.emitracker.domain.Money.inr(behind.installments.subList(1, 4).sumOf { it.total })
        assertTrue(text, text.contains("Also overdue: 3 EMIs (#2–#4) · $overdueTotal"))
    }
}
