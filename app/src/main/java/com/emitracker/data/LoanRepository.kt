package com.emitracker.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.core.util.readText
import androidx.core.util.writeText
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.withPaid
import com.emitracker.domain.withPartPayment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/**
 * Stores loans as a small JSON file in app-private storage. A few dozen loans is tiny,
 * so the whole list is rewritten atomically on every change.
 */
class LoanRepository(context: Context) {

    private val dir = context.filesDir
    private val file = AtomicFile(File(dir, "loans.json"))
    // encodeDefaults: a saved loan must never change meaning if a default changes in a later version.
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()

    private val _loans = MutableStateFlow<List<Loan>?>(null)

    /** null until the file has been read. */
    val loans: StateFlow<List<Loan>?> = _loans.asStateFlow()

    suspend fun load() {
        mutex.withLock { current() }
    }

    suspend fun upsert(loan: Loan) = update { list ->
        if (list.any { it.id == loan.id }) list.map { if (it.id == loan.id) loan else it } else list + loan
    }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    /** Records a part payment towards EMI [number] of loan [id]; it becomes paid once fully covered. */
    suspend fun addPartPayment(id: String, number: Int, amount: Double, note: String?) = update { list ->
        list.map { loan ->
            if (loan.id != id) return@map loan
            val emi = LoanCalculator.plan(loan)?.installments?.firstOrNull { it.number == number } ?: return@map loan
            loan.withPartPayment(number, emi.total, amount, LocalDate.now(), note)
        }
    }

    /** Replaces every loan (used by Import), converting old-style loans the same way loading does. */
    suspend fun replaceAll(loans: List<Loan>) = update { loans.map(::withPaidTracking) }

    /** Detaches every loan from person [personId]; the loans themselves are kept. */
    suspend fun unlinkPerson(personId: String) = update { list -> com.emitracker.domain.unlinkPerson(list, personId) }

    /** Marks EMIs [numbers] of loan [id] as paid, or back to unpaid. */
    /**
     * Marks EMIs paid or unpaid. A [note] given when marking paid is kept for each of [numbers];
     * marking unpaid drops their notes.
     */
    suspend fun setPaid(id: String, numbers: Set<Int>, paid: Boolean, note: String? = null) = update { list ->
        list.map { loan -> if (loan.id == id) loan.withPaid(numbers, paid, note) else loan }
    }

    private suspend fun update(transform: (List<Loan>) -> List<Loan>) = mutex.withLock {
        val next = transform(current())
        _loans.value = next
        withContext(Dispatchers.IO) {
            try {
                file.writeText(json.encodeToString(next))
            } catch (e: Exception) {
                Log.e("LoanRepository", "Could not save loans", e)
            }
        }
    }

    /** Must be called with [mutex] held. */
    private suspend fun current(): List<Loan> {
        _loans.value?.let { return it }
        val loaded = withContext(Dispatchers.IO) { readFromDisk() }
        val migrated = loaded.map(::withPaidTracking)
        if (migrated != loaded) {
            withContext(Dispatchers.IO) { file.writeText(json.encodeToString(migrated)) }
        }
        _loans.value = migrated
        return migrated
    }

    /**
     * Loans saved before EMIs could be marked paid relied on "paid once the due date passes".
     * Freeze that once, so those EMIs don't suddenly show as overdue.
     */
    private fun withPaidTracking(loan: Loan): Loan {
        if (loan.paidInstallments != null) return loan
        val alreadyDue = LoanCalculator.plan(loan)?.dueBefore(LocalDate.now()).orEmpty()
        return loan.copy(paidInstallments = alreadyDue)
    }

    private fun readFromDisk(): List<Loan> {
        if (!file.baseFile.exists()) return emptyList()
        val text = file.readText()
        return try {
            json.decodeFromString<List<Loan>>(text)
        } catch (e: Exception) {
            // Keep the unreadable file so the next save can't silently destroy the user's data.
            Log.e("LoanRepository", "Could not read loans.json; keeping a copy", e)
            File(dir, "loans.corrupt-${System.currentTimeMillis()}.json").writeText(text)
            emptyList()
        }
    }
}
