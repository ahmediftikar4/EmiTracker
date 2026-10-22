package com.emitracker.ui.edit

import com.emitracker.domain.InputMode
import com.emitracker.domain.LoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoanFormTest {
    private val base = LoanForm(
        name = "Phone",
        principal = "60000",
        tenure = "6",
        rate = "15",
        firstEmiEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(),
    )

    @Test
    fun `valid form becomes a loan with blank optionals as zero`() {
        val loan = base.toLoan("id", 1L)!!
        assertEquals(60000.0, loan.principal, 0.0)
        assertEquals(0.0, loan.processingFee, 0.0)
        assertEquals(0.0, loan.monthlyCharge, 0.0)
        assertEquals(18.0, loan.gstRate, 0.0)
    }

    @Test
    fun `missing name blocks saving but not the live preview`() {
        val unnamed = base.copy(name = " ")
        assertNull(unnamed.toLoan("id", 1L))
        assertNotNull(unnamed.toLoan("id", 1L, requireName = false))
    }

    @Test
    fun `EMI that cannot repay the loan is explained`() {
        val form = base.copy(mode = InputMode.EMI, emi = "9000")
        assertTrue(form.validate().emi!!.startsWith("Too low"))
        assertNull(form.copy(emi = "10500").validate().emi)
    }

    @Test
    fun `out of range values are rejected`() {
        assertNotNull(base.copy(tenure = "0").validate().tenure)
        assertNotNull(base.copy(rate = "101").validate().rate)
        assertNotNull(base.copy(fee = "120", feeIsPercent = true).validate().fee)
        assertNull(base.copy(fee = "120", feeIsPercent = false).validate().fee)
    }

    @Test
    fun `editing a saved loan round-trips through the form`() {
        val loan = base.copy(mode = InputMode.EMI, rate = "", emi = "10650.5", fee = "1.5", feeIsPercent = true)
            .toLoan("id", 1L)!!
        val again = LoanForm.from(loan, LocalDate.now()).toLoan("id", 1L)
        assertEquals(loan, again)
        assertEquals("10650.5", LoanForm.from(loan, LocalDate.now()).emi)
        assertNotNull(LoanCalculator.plan(loan))
    }

    @Test
    fun `person link survives saving and editing, and defaults to unattached`() {
        assertNull(base.toLoan("id", 1L)!!.personId)
        val linked = base.copy(personId = "p1").toLoan("id", 1L)!!
        assertEquals("p1", linked.personId)
        assertEquals("p1", LoanForm.from(linked, LocalDate.now()).personId)
        assertEquals(linked, LoanForm.from(linked, LocalDate.now()).toLoan("id", 1L))
    }
}
