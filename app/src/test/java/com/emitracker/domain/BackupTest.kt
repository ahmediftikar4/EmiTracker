package com.emitracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupTest {
    private fun loan(id: String, name: String, principal: Double = 10_000.0, personId: String? = null) = Loan(
        id = id, name = name, principal = principal, tenureMonths = 6, mode = InputMode.RATE, annualRate = 12.0,
        firstEmiEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(), createdAt = 1, paidInstallments = setOf(1),
        personId = personId,
    )

    @Test
    fun `a backup survives export and import unchanged`() {
        val backup = Backup(
            appVersion = "1.4.0",
            exportedAt = 123,
            loans = listOf(loan("l1", "Bike Loan", personId = "p1").withPaid(setOf(2), true, "UPI")),
            people = listOf(
                Person("p1", "Asha", 5).withBorrowing(Borrowing("b", "Rent", 20_000, 500.0, paidEpochDay = 20_010, paidNote = "Cash")),
            ),
        )
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun `other files are turned away with a clear message`() {
        assertThrows(BackupException::class.java) { decodeBackup("not json") }
        assertThrows(BackupException::class.java) { decodeBackup("""{"app":"Something else","loans":[]}""") }
        val newer = assertThrows(BackupException::class.java) { decodeBackup("""{"app":"EMI Tracker","format":99}""") }
        assertTrue(newer.message!!.contains("newer version"))
    }

    @Test
    fun `matches by id or name replace, the rest is added, and nothing else changes`() {
        val existingLoans = listOf(loan("l1", "Bike Loan"), loan("l2", "Phone"), loan("l3", "Kept"))
        val existingPeople = listOf(Person("p1", "Asha", createdAt = 1), Person("p2", "Ravi", createdAt = 2))
        val backup = Backup(
            loans = listOf(
                loan("l1", "Bike Loan (renamed)", principal = 1.0),     // same id
                loan("other-id", " phone ", principal = 2.0),             // same name, different id
                loan("l9", "New loan", principal = 3.0),                  // new
            ),
            people = listOf(
                Person("x", "ASHA").withBorrowing(Borrowing("b", "Rent", 20_000, 500.0)), // same name
                Person("p9", "Neha"),                                                      // new
            ),
        )
        val result = mergeBackup(existingLoans, existingPeople, backup)

        assertEquals(2, result.loansReplaced)
        assertEquals(1, result.loansAdded)
        assertEquals(1, result.peopleReplaced)
        assertEquals(1, result.peopleAdded)
        // Replaced ones keep their place and id, but take the backup's details.
        assertEquals(listOf("l1", "l2", "l3", "l9"), result.loans.map { it.id })
        assertEquals(listOf(1.0, 2.0, 10_000.0, 3.0), result.loans.map { it.principal })
        assertEquals(listOf("p1", "p2", "p9"), result.people.map { it.id })
        assertEquals("ASHA", result.people[0].name)
        assertEquals(1, result.people[0].borrowings.size)
        assertEquals(1L, result.people[0].createdAt)
        // Untouched ones are exactly as they were.
        assertEquals(existingLoans[2], result.loans[2])
        assertEquals(existingPeople[1], result.people[1])
    }

    @Test
    fun `imported loans follow their person to the id that person ends up with`() {
        val existingPeople = listOf(Person("p1", "Asha"))
        val backup = Backup(
            loans = listOf(
                loan("l1", "Bike Loan", personId = "x"),      // x is Asha in the backup, p1 here
                loan("l2", "Phone", personId = "p9"),          // p9 is new in the backup
                loan("l3", "Orphan", personId = "nobody"),     // no such person anywhere
            ),
            people = listOf(Person("x", "Asha"), Person("p9", "Neha")),
        )
        val result = mergeBackup(emptyList(), existingPeople, backup)
        assertEquals("p1", result.loans[0].personId)
        assertEquals("p9", result.loans[1].personId)
        assertNull(result.loans[2].personId)
    }
}
