package com.emitracker.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OwedByMeTest {
    private val today = LocalDate.of(2026, 12, 17)
    private val thisMonth = LocalDate.of(2026, 12, 20).toEpochDay()

    private val person = Person("1", "Asha")
        .withBorrowing(Borrowing("theirs", "Rent", 20_000, 5_000.0, dueEpochDay = thisMonth))
        .withBorrowing(Borrowing("mine", "Dinner", 20_000, 1_200.0, dueEpochDay = thisMonth, owedByMe = true))

    @Test
    fun `what you owe is kept apart from what they owe`() {
        assertEquals(5_000.0, person.borrowedTotal, 0.0)
        assertEquals(1_200.0, person.owedByMeTotal, 0.0)
    }

    @Test
    fun `what you owe never counts in their month or share image`() {
        val due = monthDue(emptyList(), person.borrowings, today)
        assertEquals(listOf("theirs"), due.borrowings.map { it.id })
        assertEquals(5_000.0, due.total, 0.0)
    }

    @Test
    fun `dues you owe take part payments and paid marks like any other`() {
        val part = person.withBorrowingPartPayment("mine", 200.0, today, "UPI")
        assertEquals(1_000.0, part.owedByMeTotal, 0.0)
        assertEquals(5_000.0, part.borrowedTotal, 0.0)
        val paid = part.withBorrowingPaid("mine", today, "Cash")
        assertEquals(0.0, paid.owedByMeTotal, 0.0)
        assertTrue(paid.borrowings.first { it.id == "mine" }.owedByMe)
    }

    @Test
    fun `dues saved before this existed are what they owe you`() {
        val loaded = Json { ignoreUnknownKeys = true }.decodeFromString<Person>(
            """{"id":"1","name":"Asha","borrowings":[{"id":"a","name":"Rent","epochDay":20000,"amount":100.0}]}""",
        )
        assertFalse(loaded.borrowings.single().owedByMe)
        assertEquals(100.0, loaded.borrowedTotal, 0.0)
        assertEquals(0.0, loaded.owedByMeTotal, 0.0)
    }
}
