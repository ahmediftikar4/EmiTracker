package com.emitracker.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PersonTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun loan(id: String, personId: String?) = Loan(
        id = id, name = "Loan $id", principal = 10_000.0, tenureMonths = 6, mode = InputMode.RATE,
        annualRate = 12.0, firstEmiEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(), personId = personId,
    )

    @Test
    fun `loans saved before people existed load as unattached`() {
        // Exactly the shape the previous version wrote: no personId field.
        val old = """[{"id":"a","name":"Bike Loan","lender":"Example Bank","principal":120000.0,"tenureMonths":24,
            "mode":"RATE","annualRate":10.5,"emi":0.0,"firstEmiEpochDay":20000,"gstOnInterest":false,
            "gstRate":18.0,"processingFee":0.0,"processingFeeIsPercent":false,"monthlyCharge":0.0,
            "createdAt":1,"paidInstallments":[1,2,3]}]"""
        val loans = json.decodeFromString<List<Loan>>(old)
        assertEquals(1, loans.size)
        assertNull(loans[0].personId)
        assertEquals(setOf(1, 2, 3), loans[0].paidInstallments)
    }

    @Test
    fun `deleting a person keeps every loan and only unlinks theirs`() {
        val loans = listOf(loan("1", "p1"), loan("2", "p2"), loan("3", null), loan("4", "p1"))
        val after = unlinkPerson(loans, "p1")
        assertEquals(loans.map { it.id }, after.map { it.id })
        assertEquals(listOf(null, "p2", null, null), after.map { it.personId })
        assertEquals(loans.map { it.copy(personId = null) }, after.map { it.copy(personId = null) })
    }

    @Test
    fun `names are cleaned and duplicates caught regardless of case or spaces`() {
        assertEquals("Asha Rao", cleanPersonName("  Asha    Rao "))
        val people = listOf(Person("1", "Asha"), Person("2", "Ravi"))
        assertTrue(isDuplicateName(people, " asha "))
        assertFalse(isDuplicateName(people, "Asha R"))
    }

    @Test
    fun `people saved before borrowings existed load with none`() {
        val people = json.decodeFromString<List<Person>>("""[{"id":"1","name":"Asha","createdAt":5}]""")
        assertEquals(emptyList<Borrowing>(), people[0].borrowings)
        assertEquals(0.0, people[0].borrowedTotal, 0.0)
    }

    @Test
    fun `borrowings add up, update in place and delete`() {
        val day = LocalDate.of(2026, 10, 1).toEpochDay()
        var person = Person("1", "Asha")
            .withBorrowing(Borrowing("a", "Phone repair", day, 2_500.0))
            .withBorrowing(Borrowing("b", "Rent", day + 3, 12_000.5))
        assertEquals(14_500.5, person.borrowedTotal, 0.001)

        person = person.withBorrowing(Borrowing("a", "Phone repair", day, 3_000.0))
        assertEquals(listOf("a", "b"), person.borrowings.map { it.id })
        assertEquals(15_000.5, person.borrowedTotal, 0.001)

        person = person.withoutBorrowing("b")
        assertEquals(listOf("a"), person.borrowings.map { it.id })
        assertEquals(3_000.0, person.borrowedTotal, 0.001)
    }

    @Test
    fun `borrowings survive a save and load`() {
        val writer = Json { encodeDefaults = true }
        val person = Person("1", "Asha").withBorrowing(Borrowing("a", "Rent", 20_000, 1_234.5, createdAt = 9))
        val back = json.decodeFromString<List<Person>>(writer.encodeToString(listOf(person)))
        assertEquals(listOf(person), back)
    }

    @Test
    fun `typed amounts accept grouping and reject nonsense`() {
        assertEquals(12_500.5, parseBorrowedAmount(" 12,500.50 ")!!, 0.0)
        assertNull(parseBorrowedAmount(""))
        assertNull(parseBorrowedAmount("0"))
        assertNull(parseBorrowedAmount("1.2.3"))
    }

    @Test
    fun `EMI payment comments are kept when paid and dropped when unpaid`() {
        val loan = loan("a", null).withPaid(setOf(1, 2), paid = true, note = "  Paid in cash ")
        assertEquals(setOf(1, 2), loan.paidInstallments)
        assertEquals(mapOf(1 to "Paid in cash", 2 to "Paid in cash"), loan.paidNotes)

        // A later payment without a comment leaves the earlier comments alone.
        val more = loan.withPaid(setOf(3), paid = true, note = " ")
        assertEquals(setOf(1, 2, 3), more.paidInstallments)
        assertEquals(setOf(1, 2), more.paidNotes.keys)

        val undone = more.withPaid(setOf(2), paid = false)
        assertEquals(setOf(1, 3), undone.paidInstallments)
        assertEquals(mapOf(1 to "Paid in cash"), undone.paidNotes)

        // Saved and loaded with the comments; loans saved before comments existed have none.
        val back = json.decodeFromString<Loan>(Json { encodeDefaults = true }.encodeToString(undone))
        assertEquals(undone, back)
        assertTrue(loan("b", null).paidNotes.isEmpty())
    }

    @Test
    fun `other due comments are kept when paid and dropped when unpaid`() {
        val day = LocalDate.of(2026, 10, 1)
        val person = Person("1", "Asha").withBorrowing(Borrowing("a", "Rent", day.toEpochDay(), 500.0))
        val paid = person.withBorrowingPaid("a", day, "  Paid to my account ")
        assertEquals("Paid to my account", paid.borrowings.single().paidNote)
        assertNull(person.withBorrowingPaid("a", day, "  ").borrowings.single().paidNote)
        val unpaid = paid.withBorrowingPaid("a", null, "ignored")
        assertNull(unpaid.borrowings.single().paidNote)
        assertNull(unpaid.borrowings.single().paidEpochDay)
    }
}
