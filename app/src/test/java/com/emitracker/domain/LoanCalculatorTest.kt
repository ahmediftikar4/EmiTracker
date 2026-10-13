package com.emitracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoanCalculatorTest {

    private fun loan(
        principal: Double = 100_000.0,
        months: Int = 12,
        rate: Double = 12.0,
        mode: InputMode = InputMode.RATE,
        emi: Double = 0.0,
        gstOnInterest: Boolean = true,
        fee: Double = 0.0,
        feeIsPercent: Boolean = false,
        monthlyCharge: Double = 0.0,
        first: LocalDate = LocalDate.of(2026, 1, 5),
    ) = Loan(
        id = "t", name = "Test", principal = principal, tenureMonths = months, mode = mode,
        annualRate = rate, emi = emi, firstEmiEpochDay = first.toEpochDay(),
        gstOnInterest = gstOnInterest, processingFee = fee, processingFeeIsPercent = feeIsPercent,
        monthlyCharge = monthlyCharge,
    )

    @Test
    fun `standard EMI matches known values`() {
        assertEquals(8884.88, LoanCalculator.emiFor(100_000.0, 12.0, 12), 0.001)
        // 50 lakh home loan, 8.5% for 20 years -> ₹43,391.16
        assertEquals(43391.16, LoanCalculator.emiFor(5_000_000.0, 8.5, 240), 0.01)
        assertEquals(10_000.0, LoanCalculator.emiFor(30_000.0, 0.0, 3), 0.001)
    }

    @Test
    fun `first month split and GST on interest`() {
        val plan = LoanCalculator.plan(loan())!!
        val m1 = plan.installments.first()
        assertEquals(1000.00, m1.interest, 0.001)
        assertEquals(7884.88, m1.principal, 0.001)
        assertEquals(180.00, m1.interestGst, 0.001)
        assertEquals(92115.12, m1.balance, 0.001)
        assertEquals(9064.88, m1.total, 0.001)
    }

    @Test
    fun `schedule repays the principal exactly and ends at zero`() {
        for (months in listOf(1, 3, 12, 37, 240, 360)) {
            for (rate in listOf(0.0, 7.25, 13.0, 36.0)) {
                val plan = LoanCalculator.plan(loan(principal = 1_234_567.89, months = months, rate = rate))!!
                assertEquals("n=$months r=$rate", months, plan.installments.size)
                assertEquals("n=$months r=$rate", 1_234_567.89, plan.totalPrincipal, 0.001)
                assertEquals(0.0, plan.installments.last().balance, 0.0)
                // The final EMI absorbs the paise rounding of every earlier EMI, compounded at the
                // loan rate, so it can never drift further than that from the regular EMI.
                val r = rate / 1200
                val growth = if (r == 0.0) months.toDouble() else (Math.pow(1 + r, months.toDouble()) - 1) / r
                val maxDrift = 0.005 * growth + 0.005 * months + 0.01
                val drift = kotlin.math.abs(plan.installments.last().emi - plan.emi)
                assertTrue("n=$months r=$rate drift=$drift > $maxDrift", drift <= maxDrift)
            }
        }
    }

    @Test
    fun `rate is recovered from EMI`() {
        for (rate in listOf(1.0, 9.99, 14.0, 24.0, 42.0)) {
            for (months in listOf(3, 6, 24, 120, 300)) {
                val emi = LoanCalculator.emiFor(250_000.0, rate, months)
                val solved = LoanCalculator.annualRateFor(250_000.0, emi, months)!!
                assertEquals("r=$rate n=$months", rate, solved, 0.02)
            }
        }
    }

    @Test
    fun `EMI mode builds the same schedule as rate mode`() {
        val byRate = LoanCalculator.plan(loan())!!
        val byEmi = LoanCalculator.plan(loan(mode = InputMode.EMI, emi = 8884.88, rate = 0.0))!!
        assertEquals(12.0, byEmi.annualRate, 0.005)
        assertEquals(byRate.totalInterest, byEmi.totalInterest, 0.5)
        assertEquals(100_000.0, byEmi.totalPrincipal, 0.001)
    }

    @Test
    fun `EMI too small to repay is rejected`() {
        assertNull(LoanCalculator.annualRateFor(100_000.0, 8000.0, 12))
        assertNull(LoanCalculator.plan(loan(mode = InputMode.EMI, emi = 8000.0)))
        // n × EMI equal to principal (within rounding) is a zero-interest loan.
        assertEquals(0.0, LoanCalculator.annualRateFor(1000.0, 333.33, 3)!!, 0.0)
        val zero = LoanCalculator.plan(loan(principal = 1000.0, months = 3, mode = InputMode.EMI, emi = 333.33))!!
        assertEquals(333.34, zero.installments.last().emi, 0.001)
    }

    @Test
    fun `processing fee and its GST land in the first month`() {
        val plan = LoanCalculator.plan(loan(fee = 1.0, feeIsPercent = true, monthlyCharge = 50.0))!!
        assertEquals(1000.0, plan.processingFee, 0.001)
        assertEquals(180.0, plan.processingFeeGst, 0.001)
        val m1 = plan.installments[0]
        assertEquals(1050.0, m1.charges, 0.001)
        assertEquals(360.0, m1.gst, 0.001)
        assertEquals(8884.88 + 360 + 1050, m1.total, 0.001)
        val m2 = plan.installments[1]
        assertEquals(50.0, m2.charges, 0.001)
        assertEquals(0.0, m2.feeGst, 0.001)
        assertEquals(plan.totalInterestGst + 180.0, plan.totalGst, 0.001)
        assertEquals(plan.totalPayable - 100_000.0, plan.totalCost, 0.001)
    }

    @Test
    fun `GST can be turned off for interest`() {
        val plan = LoanCalculator.plan(loan(gstOnInterest = false))!!
        assertEquals(0.0, plan.totalGst, 0.0)
        assertEquals(plan.emi, plan.installments[3].total, 0.001)
    }

    @Test
    fun `effective rate includes GST and charges`() {
        val plain = LoanCalculator.plan(loan(gstOnInterest = false))!!
        assertEquals(12.0, plain.effectiveAnnualRate, 0.01)
        val withGst = LoanCalculator.plan(loan())!!
        // 18% GST on interest pushes a 12% loan to roughly 14.1-14.2%.
        assertTrue(withGst.effectiveAnnualRate in 14.0..14.3)
        val noCost = LoanCalculator.plan(loan(rate = 0.0))!!
        assertEquals(0.0, noCost.effectiveAnnualRate, 0.0)
    }

    @Test
    fun `due dates keep the same day of month and clamp short months`() {
        val plan = LoanCalculator.plan(loan(months = 4, first = LocalDate.of(2027, 1, 31)))!!
        assertEquals(
            listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"),
            plan.installments.map { it.dueDate.toString() },
        )
    }

    private fun planPaid(vararg paid: Int, first: LocalDate = LocalDate.of(2026, 1, 5)) =
        LoanCalculator.plan(loan(first = first).copy(paidInstallments = paid.toSet()))!!

    @Test
    fun `progress follows the EMIs marked as paid`() {
        val today = LocalDate.of(2026, 5, 1)  // EMIs #1-#4 (Jan-Apr) are due before today, #5 is on 5 May
        val upToDate = planPaid(1, 2, 3, 4).progress(today)
        assertEquals(4, upToDate.paidCount)
        assertEquals(5, upToDate.next!!.number)
        assertTrue(upToDate.overdue.isEmpty())

        val plan = planPaid(1, 2, 3, 4)
        assertEquals(plan.installments[3].balance, upToDate.outstandingPrincipal, 0.001)
        assertEquals(plan.installments.drop(4).sumOf { it.total }, upToDate.remainingPayable, 0.01)
    }

    @Test
    fun `unpaid EMIs past their due date are overdue`() {
        val today = LocalDate.of(2026, 5, 12)
        val plan = planPaid(1, 2)
        val progress = plan.progress(today)
        assertEquals(listOf(3, 4, 5), progress.overdue.map { it.number })
        assertEquals(3, progress.next!!.number)
        assertEquals(plan.installments.subList(2, 5).sumOf { it.total }, progress.overdueAmount, 0.01)
        assertEquals(InstallmentStatus.PAID, plan.status(plan.installments[0], today))
        assertEquals(InstallmentStatus.OVERDUE, plan.status(plan.installments[2], today))
        assertEquals(InstallmentStatus.UPCOMING, plan.status(plan.installments[5], today))
        // Due today is not overdue yet.
        assertEquals(InstallmentStatus.UPCOMING, plan.status(plan.installments[4], LocalDate.of(2026, 5, 5)))
    }

    @Test
    fun `EMIs can be marked out of order`() {
        val plan = planPaid(1, 3)
        val progress = plan.progress(LocalDate.of(2026, 1, 1))
        assertEquals(2, progress.paidCount)
        assertEquals(2, progress.next!!.number)
        val expected = 100_000.0 - plan.installments[0].principal - plan.installments[2].principal
        assertEquals(expected, progress.outstandingPrincipal, 0.001)
        assertEquals(listOf(2), plan.unpaidBefore(plan.installments[3]).map { it.number })
    }

    @Test
    fun `loan closes only when every EMI is marked paid`() {
        val afterEnd = LocalDate.of(2027, 6, 1)
        val nonePaid = planPaid().progress(afterEnd)
        assertTrue(!nonePaid.isClosed)
        assertEquals(12, nonePaid.overdue.size)

        val allPaid = planPaid(*(1..12).toList().toIntArray()).progress(afterEnd)
        assertTrue(allPaid.isClosed)
        assertNull(allPaid.next)
        assertEquals(0.0, allPaid.outstandingPrincipal, 0.0)
        assertEquals(0.0, allPaid.remainingPayable, 0.0)
    }

    @Test
    fun `due-before lists EMIs due strictly before a date`() {
        val plan = planPaid()
        assertEquals(setOf(1, 2), plan.dueBefore(LocalDate.of(2026, 3, 5)))
        assertEquals(emptySet<Int>(), plan.dueBefore(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun `invalid inputs give no plan`() {
        assertNull(LoanCalculator.plan(loan(principal = 0.0)))
        assertNull(LoanCalculator.plan(loan(months = 0)))
        assertNull(LoanCalculator.plan(loan(rate = -1.0)))
        assertNotNull(LoanCalculator.plan(loan(months = 1)))
    }
}

class MoneyTest {
    @Test
    fun `indian digit grouping`() {
        assertEquals("₹12,34,567.89", Money.inr(1_234_567.891))
        assertEquals("₹999.00", Money.inr(999.0))
        assertEquals("₹1,000.00", Money.inr(999.999))
        assertEquals("₹1,00,00,000.00", Money.inr(10_000_000.0))
        assertEquals("1,00,000", Money.compact(99_999.6))
        assertEquals("-₹1,500.50", Money.inr(-1500.5))
        assertEquals("₹0.00", Money.inr(-0.001))
    }

    @Test
    fun `table cells shorten crores and dash zeros`() {
        assertEquals("44,92,823", Money.cell(4_492_823.4))
        assertEquals("1.23 Cr", Money.cell(12_345_678.0))
        assertEquals("–", Money.cell(0.2, dashIfZero = true))
        assertEquals("0", Money.cell(0.0))
    }

    @Test
    fun `percent trims trailing zeros`() {
        assertEquals("12%", Money.percent(12.0))
        assertEquals("10.5%", Money.percent(10.5))
        assertEquals("14.16%", Money.percent(14.1649))
    }

    @Test
    fun `financial year labels`() {
        assertEquals("FY 2025-26", Dates.financialYear(LocalDate.of(2026, 3, 31)))
        assertEquals("FY 2026-27", Dates.financialYear(LocalDate.of(2026, 4, 1)))
        assertEquals("FY 2099-00", Dates.financialYear(LocalDate.of(2099, 5, 1)))
    }
}
