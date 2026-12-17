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
    /** What they still owe on their other dues, net of part payments. */
    val borrowedTotal: Double get() = borrowings.filterNot { it.owedByMe }.sumOf { it.leftToPay }

    /** What you still owe them, net of part payments. */
    val owedByMeTotal: Double get() = borrowings.filter { it.owedByMe }.sumOf { it.leftToPay }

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
    /** Part payments towards it (kept as history once it is fully paid). */
    val partPayments: List<PartPayment> = emptyList(),
    /** True when you owe it to the person; false (the default) when they owe it to you. */
    val owedByMe: Boolean = false,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    val dueDate: LocalDate? get() = dueEpochDay?.let(LocalDate::ofEpochDay)
    val paidDate: LocalDate? get() = paidEpochDay?.let(LocalDate::ofEpochDay)
    val isPaid: Boolean get() = paidEpochDay != null

    /** How much has been paid in parts. */
    val partPaid: Double get() = round2(partPayments.sumOf { it.amount })

    /** What is still owed: nothing once paid, otherwise the amount less any part payments. */
    val leftToPay: Double get() = if (isPaid) 0.0 else round2((amount - partPaid).coerceAtLeast(0.0))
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
                    // Marking unpaid starts over: earlier part payments go too.
                    partPayments = if (paidOn == null) emptyList() else it.partPayments,
                )
            }
        },
    )

/**
 * Records a part payment of [amount] towards one borrowing. Once its part payments add up to the
 * amount owed it is marked paid on [paidOn], with [note] as its paid comment.
 */
fun Person.withBorrowingPartPayment(id: String, amount: Double, paidOn: LocalDate, note: String? = null): Person =
    copy(
        borrowings = borrowings.map { b ->
            if (b.id != id) return@map b
            val cleanNote = note?.trim()?.ifEmpty { null }
            val payments = b.partPayments + PartPayment(round2(amount), paidOn.toEpochDay(), cleanNote)
            val withPayment = b.copy(partPayments = payments)
            if (settles(payments.sumOf { it.amount }, b.amount)) {
                withPayment.copy(paidEpochDay = paidOn.toEpochDay(), paidNote = cleanNote)
            } else {
                withPayment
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
