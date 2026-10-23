package com.emitracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emitracker.data.LoanRepository
import com.emitracker.data.PeopleRepository
import com.emitracker.domain.Borrowing
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Person
import com.emitracker.domain.cleanPersonName
import com.emitracker.domain.withBorrowing
import com.emitracker.domain.withBorrowingPaid
import com.emitracker.domain.withoutBorrowing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

class LoansViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LoanRepository(app)
    private val peopleRepository = PeopleRepository(app)

    /** People loans can be attached to, in the order they were added; null while loading. */
    val people: StateFlow<List<Person>?> = peopleRepository.people
        .map { list -> list?.sortedBy { it.createdAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Every saved loan with its computed schedule; null while loading. */
    val plans: StateFlow<List<LoanPlan>?> = repository.loans
        .map { loans -> loans?.sortedBy { it.createdAt }?.mapNotNull(LoanCalculator::plan) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repository.load() }
        viewModelScope.launch { peopleRepository.load() }
    }

    fun addPerson(name: String) {
        val clean = cleanPersonName(name)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            peopleRepository.add(Person(UUID.randomUUID().toString(), clean, System.currentTimeMillis()))
        }
    }

    /** Removes a person. Their loans are kept and become unattached. */
    fun deletePerson(id: String) {
        viewModelScope.launch {
            repository.unlinkPerson(id)
            peopleRepository.delete(id)
        }
    }

    /** Adds [borrowing] to the person, or updates it if it is already there. */
    fun saveBorrowing(personId: String, borrowing: Borrowing) {
        viewModelScope.launch { peopleRepository.updatePerson(personId) { it.withBorrowing(borrowing) } }
    }

    /** Marks an other due paid today, or back to unpaid. */
    fun setBorrowingPaid(personId: String, borrowingId: String, paid: Boolean) {
        val paidOn = if (paid) LocalDate.now() else null
        viewModelScope.launch { peopleRepository.updatePerson(personId) { it.withBorrowingPaid(borrowingId, paidOn) } }
    }

    fun deleteBorrowing(personId: String, borrowingId: String) {
        viewModelScope.launch { peopleRepository.updatePerson(personId) { it.withoutBorrowing(borrowingId) } }
    }

    fun save(loan: Loan) {
        viewModelScope.launch { repository.upsert(loan) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun setPaid(id: String, numbers: Set<Int>, paid: Boolean) {
        viewModelScope.launch { repository.setPaid(id, numbers, paid) }
    }
}
