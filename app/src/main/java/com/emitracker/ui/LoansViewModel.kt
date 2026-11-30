package com.emitracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emitracker.data.LoanRepository
import com.emitracker.data.PeopleRepository
import com.emitracker.BuildConfig
import com.emitracker.domain.Backup
import com.emitracker.domain.Borrowing
import com.emitracker.domain.ImportResult
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Person
import com.emitracker.domain.cleanPersonName
import com.emitracker.domain.decodeBackup
import com.emitracker.domain.encodeBackup
import com.emitracker.domain.mergeBackup
import com.emitracker.domain.withBorrowing
import com.emitracker.domain.withBorrowingPaid
import com.emitracker.domain.withBorrowingPartPayment
import com.emitracker.domain.withoutBorrowing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    fun setBorrowingPaid(personId: String, borrowingId: String, paid: Boolean, note: String? = null) {
        val paidOn = if (paid) LocalDate.now() else null
        viewModelScope.launch { peopleRepository.updatePerson(personId) { it.withBorrowingPaid(borrowingId, paidOn, note) } }
    }

    /** Records a part payment towards an other due, made today. */
    fun addBorrowingPartPayment(personId: String, borrowingId: String, amount: Double, note: String?) {
        viewModelScope.launch {
            peopleRepository.updatePerson(personId) { it.withBorrowingPartPayment(borrowingId, amount, LocalDate.now(), note) }
        }
    }

    fun deleteBorrowing(personId: String, borrowingId: String) {
        viewModelScope.launch { peopleRepository.updatePerson(personId) { it.withoutBorrowing(borrowingId) } }
    }

    /** Everything as a backup file's text; null while the data is still loading. */
    fun exportBackup(): String? {
        val loans = repository.loans.value ?: return null
        val people = peopleRepository.people.value ?: return null
        return encodeBackup(
            Backup(appVersion = BuildConfig.VERSION_NAME, exportedAt = System.currentTimeMillis(), loans = loans, people = people),
        )
    }

    /**
     * Reads a backup file and works out what importing it would do, without changing anything.
     * Fails with a message for the user when the file can't be imported or the data is still loading.
     */
    fun previewImport(text: String): Result<Pair<Backup, ImportResult>> = runCatching {
        val backup = decodeBackup(text)
        val loans = repository.loans.value ?: error("Still loading, try again in a moment.")
        val people = peopleRepository.people.value ?: error("Still loading, try again in a moment.")
        backup to mergeBackup(loans, people, backup)
    }

    /**
     * Imports [backup]: matching loans and people are replaced, the rest added. The data as it was
     * just before is kept in the app's private files (backups/before-import.json) as a safety net.
     */
    fun applyImport(backup: Backup, onDone: (ImportResult) -> Unit) {
        viewModelScope.launch {
            val loans = repository.loans.value ?: return@launch
            val people = peopleRepository.people.value ?: return@launch
            val before = exportBackup()
            if (before != null) {
                withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().filesDir, "backups").apply { mkdirs() }
                    File(dir, "before-import.json").writeText(before)
                }
            }
            val result = mergeBackup(loans, people, backup)
            // People first, so no loan ever points at a person that isn't saved yet.
            peopleRepository.replaceAll(result.people)
            repository.replaceAll(result.loans)
            onDone(result)
        }
    }

    fun save(loan: Loan) {
        viewModelScope.launch { repository.upsert(loan) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun setPaid(id: String, numbers: Set<Int>, paid: Boolean, note: String? = null) {
        viewModelScope.launch { repository.setPaid(id, numbers, paid, note) }
    }

    /** Records a part payment towards EMI [number] of loan [id], made today. */
    fun addPartPayment(id: String, number: Int, amount: Double, note: String?) {
        viewModelScope.launch { repository.addPartPayment(id, number, amount, note) }
    }
}
