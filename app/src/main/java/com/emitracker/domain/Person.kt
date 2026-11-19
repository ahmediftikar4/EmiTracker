package com.emitracker.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Someone a loan can be attached to (for example the family member it is for). */
@Serializable
data class Person(
    val id: String,
    val name: String,
    val createdAt: Long = 0L,
    /** Money this person borrowed outside any loan, in the order it was added. */
    val borrowings: List<Borrowing> = emptyList(),
) {
    /** What they still owe: the other dues not marked paid. */
    val borrowedTotal: Double get() = borrowings.filterNot { it.isPaid }.sumOf { it.amount }

    /** Every other due, paid or not. */
    val borrowingsTotal: Double get() = borrowings.sumOf { it.amount }
}

/** A personal borrowing: what it was for, when it was borrowed, when it is due, and how much. */
@Serializable
data class Borrowing(
    val id: String,
    val name: String,
    /** The day it was borrowed, as [LocalDate.toEpochDay]. */
    val epochDay: Long,
    val amount: Double,
    val createdAt: Long = 0L,
    /** The day it is due back, as [LocalDate.toEpochDay]; null when no due date was set. */
    val dueEpochDay: Long? = null,
    /** The day it was marked paid, as [LocalDate.toEpochDay]; null while it is unpaid. */
    val paidEpochDay: Long? = null,
    /** Optional comment given when it was marked paid ("Paid in cash"). */
    val paidNote: String? = null,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    val dueDate: LocalDate? get() = dueEpochDay?.let(LocalDate::ofEpochDay)
    val paidDate: LocalDate? get() = paidEpochDay?.let(LocalDate::ofEpochDay)
    val isPaid: Boolean get() = paidEpochDay != null
}

/** [person] with [borrowing] added, or replacing the one with the same id. */
fun Person.withBorrowing(borrowing: Borrowing): Person =
    if (borrowings.any { it.id == borrowing.id }) {
        copy(borrowings = borrowings.map { if (it.id == borrowing.id) borrowing else it })
    } else {
        copy(borrowings = borrowings + borrowing)
    }

/** Marks one borrowing paid on [paidOn] with an optional [note], or unpaid (and note-less) when [paidOn] is null. */
fun Person.withBorrowingPaid(id: String, paidOn: LocalDate?, note: String? = null): Person =
    copy(
        borrowings = borrowings.map {
            if (it.id != id) {
                it
            } else {
                it.copy(
                    paidEpochDay = paidOn?.toEpochDay(),
                    paidNote = note?.trim()?.takeIf { paidOn != null && it.isNotEmpty() },
                )
            }
        },
    )

fun Person.withoutBorrowing(id: String): Person = copy(borrowings = borrowings.filterNot { it.id == id })

/** A typed rupee amount ("12,500.50") as a number; null unless it is a positive amount. */
fun parseBorrowedAmount(text: String): Double? =
    text.trim().replace(",", "").toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }

/** [name] cleaned up for saving: trimmed, inner spaces collapsed. */
fun cleanPersonName(name: String): String = name.trim().replace(Regex("\\s+"), " ")

/** Whether [name] is already taken in [people], ignoring case and extra spaces. */
fun isDuplicateName(people: List<Person>, name: String): Boolean {
    val wanted = cleanPersonName(name).lowercase()
    return people.any { cleanPersonName(it.name).lowercase() == wanted }
}

/** Loans with [personId] detached from that person; every loan is kept. */
fun unlinkPerson(loans: List<Loan>, personId: String): List<Loan> =
    loans.map { if (it.personId == personId) it.copy(personId = null) else it }
