package com.emitracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.emitracker.data.LoanRepository
import com.emitracker.domain.Loan
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.LoanPlan
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LoansViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LoanRepository(app)

    /** Every saved loan with its computed schedule; null while loading. */
    val plans: StateFlow<List<LoanPlan>?> = repository.loans
        .map { loans -> loans?.sortedBy { it.createdAt }?.mapNotNull(LoanCalculator::plan) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repository.load() }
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
