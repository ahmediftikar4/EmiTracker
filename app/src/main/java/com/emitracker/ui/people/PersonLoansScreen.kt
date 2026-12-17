package com.emitracker.ui.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Borrowing
import com.emitracker.domain.Dates
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.domain.Person
import com.emitracker.domain.monthDue
import com.emitracker.domain.parseBorrowedAmount
import com.emitracker.ui.components.PaidNote
import com.emitracker.ui.components.PaidRequest
import com.emitracker.ui.components.PaidRequestDialog
import com.emitracker.ui.components.PaymentAmountChoice
import com.emitracker.ui.components.PaymentCommentField
import com.emitracker.ui.components.validPartAmount
import com.emitracker.ui.edit.DateField
import com.emitracker.ui.edit.MILLIS_PER_DAY
import com.emitracker.ui.home.LoanList
import com.emitracker.ui.home.SectionLabel
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * One person's page: a summary card that includes their other dues (personal borrowings), then
 * their loans (the same cards as the Loans tab), then the other dues, unpaid first, then paid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonLoansScreen(
    person: Person,
    plans: List<LoanPlan>,
    today: LocalDate,
    onBack: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onSetPaid: (loanId: String, numbers: Set<Int>, paid: Boolean, note: String?) -> Unit,
    onPartPayment: (loanId: String, number: Int, amount: Double, note: String?) -> Unit,
    onShare: (loanId: String) -> Unit,
    onSaveBorrowing: (Borrowing) -> Unit,
    onDeleteBorrowing: (String) -> Unit,
    onSetBorrowingPaid: (borrowingId: String, paid: Boolean, note: String?) -> Unit,
    onBorrowingPartPayment: (borrowingId: String, amount: Double, note: String?) -> Unit,
    onSharePerson: () -> Unit,
) {
    var paidRequest by remember { mutableStateOf<PaidRequest?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    // The other due waiting for a paid/unpaid confirmation.
    var togglingId by rememberSaveable { mutableStateOf<String?>(null) }
    // The part-paid other due whose part payments are about to be cleared.
    var clearingId by rememberSaveable { mutableStateOf<String?>(null) }
    // Latest first; entries on the same day in the order they were added.
    val borrowings = remember(person.borrowings) {
        person.borrowings.sortedWith(compareByDescending<Borrowing> { it.epochDay }.thenByDescending { it.createdAt })
    }
    val (unpaid, paid) = remember(borrowings) { borrowings.partition { !it.isPaid } }
    // Unpaid dues split by who owes whom.
    val (owedByMe, owedToMe) = remember(unpaid) { unpaid.partition { it.owedByMe } }
    val due = remember(plans, person.borrowings, today) { monthDue(plans, person.borrowings, today) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (plans.isNotEmpty() || borrowings.isNotEmpty()) {
                        IconButton(onClick = onSharePerson) {
                            Icon(Icons.Default.Share, contentDescription = "Share ${person.name}'s monthly summary")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add due") },
            )
        },
    ) { padding ->
        if (plans.isEmpty() && borrowings.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("Nothing for ${person.name} yet", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Add money they owe you, or you owe them, with Add due. To attach a loan, open it, tap edit, " +
                        "and choose ${person.name} under Person.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LoanList(
                plans = plans,
                today = today,
                onOpenLoan = onOpenLoan,
                onMarkPaid = { plan, installment -> paidRequest = PaidRequest(plan.loan.id, installment.number, true) },
                onShare = onShare,
                onAbout = null,
                padding = padding,
                borrowedTotal = person.borrowedTotal,
                owedByMeTotal = person.owedByMeTotal,
                monthDue = due,
                moreItems = {
                    if (owedToMe.isNotEmpty()) {
                        item(key = "borrowings", contentType = "label") {
                            SectionLabel("Other dues · ${owedToMe.size}", Modifier.animateItem())
                        }
                        items(owedToMe, key = { it.id }, contentType = { "borrowing" }) { borrowing ->
                            BorrowingCard(
                                borrowing,
                                today,
                                onClick = { editingId = borrowing.id },
                                onTogglePaid = { togglingId = borrowing.id },
                                onClearParts = { clearingId = borrowing.id },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    if (owedByMe.isNotEmpty()) {
                        item(key = "owed-by-me", contentType = "label") {
                            SectionLabel("You owe ${person.name} · ${owedByMe.size}", Modifier.animateItem())
                        }
                        items(owedByMe, key = { it.id }, contentType = { "borrowing" }) { borrowing ->
                            BorrowingCard(
                                borrowing,
                                today,
                                onClick = { editingId = borrowing.id },
                                onTogglePaid = { togglingId = borrowing.id },
                                onClearParts = { clearingId = borrowing.id },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    if (paid.isNotEmpty()) {
                        item(key = "paid-borrowings", contentType = "label") {
                            SectionLabel("Paid dues · ${paid.size}", Modifier.animateItem())
                        }
                        items(paid, key = { it.id }, contentType = { "borrowing" }) { borrowing ->
                            BorrowingCard(
                                borrowing,
                                today,
                                onClick = { editingId = borrowing.id },
                                onTogglePaid = { togglingId = borrowing.id },
                                onClearParts = { clearingId = borrowing.id },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                },
            )
        }
    }

    val editing = person.borrowings.firstOrNull { it.id == editingId }
    if (adding || editing != null) {
        BorrowingDialog(
            existing = editing,
            today = today,
            onSave = {
                onSaveBorrowing(it)
                adding = false
                editingId = null
            },
            onDelete = {
                editing?.let { onDeleteBorrowing(it.id) }
                editingId = null
            },
            onDismiss = {
                adding = false
                editingId = null
            },
        )
    }

    person.borrowings.firstOrNull { it.id == togglingId }?.let { b ->
        val markPaid = !b.isPaid
        var note by rememberSaveable(b.id) { mutableStateOf("") }
        var part by rememberSaveable(b.id) { mutableStateOf(false) }
        var partText by rememberSaveable(b.id) { mutableStateOf("") }
        val partAmount = validPartAmount(partText, b.leftToPay)
        AlertDialog(
            onDismissRequest = { togglingId = null },
            icon = { Icon(if (markPaid) Icons.Default.CheckCircle else Icons.Default.Check, contentDescription = null) },
            title = { Text(if (markPaid) "Mark ${b.name} paid?" else "Mark ${b.name} unpaid?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        when {
                            markPaid && b.owedByMe -> "${b.name}: ${Money.inr(b.amount)} you owe ${person.name}."
                            markPaid -> "${b.name}: ${Money.inr(b.amount)} owed by ${person.name}."
                            else -> "${Money.inr(b.amount)} will count towards " +
                                (if (b.owedByMe) "what you owe ${person.name}" else "what ${person.name} owes") +
                                (if (b.partPayments.isNotEmpty()) " again, and its part payments are removed." else " again.")
                        },
                    )
                    if (markPaid) {
                        Spacer(Modifier.height(12.dp))
                        PaymentAmountChoice(
                            left = b.leftToPay,
                            alreadyPaid = b.partPaid,
                            part = part,
                            onPartChange = { part = it },
                            amountText = partText,
                            onAmountTextChange = { partText = it },
                        )
                        Spacer(Modifier.height(12.dp))
                        PaymentCommentField(note, { note = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !markPaid || !part || partAmount != null,
                    onClick = {
                        val cleanNote = note.trim().ifEmpty { null }
                        if (markPaid && part) {
                            partAmount?.let { onBorrowingPartPayment(b.id, it, cleanNote) }
                        } else {
                            onSetBorrowingPaid(b.id, markPaid, cleanNote)
                        }
                        togglingId = null
                    },
                ) { Text(if (!markPaid) "Mark unpaid" else if (part) "Save payment" else "Mark paid") }
            },
            dismissButton = { TextButton(onClick = { togglingId = null }) { Text("Cancel") } },
        )
    }

    person.borrowings.firstOrNull { it.id == clearingId }?.let { b ->
        AlertDialog(
            onDismissRequest = { clearingId = null },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
            title = { Text("Clear part payments for ${b.name}?") },
            text = {
                Text("The ${Money.inr(b.partPaid)} paid so far will be removed, and the full ${Money.inr(b.amount)} will count as owed again.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetBorrowingPaid(b.id, false, null)
                    clearingId = null
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { clearingId = null }) { Text("Cancel") } },
        )
    }

    val pending = paidRequest
    val pendingPlan = plans.firstOrNull { it.loan.id == pending?.loanId }
    if (pending != null && pendingPlan != null) {
        PaidRequestDialog(
            plan = pendingPlan,
            request = pending,
            today = today,
            onConfirm = { numbers, paid, note ->
                onSetPaid(pending.loanId, numbers, paid, note)
                paidRequest = null
            },
            onPartPayment = { number, amount, note ->
                onPartPayment(pending.loanId, number, amount, note)
                paidRequest = null
            },
            onDismiss = { paidRequest = null },
        )
    }
}

@Composable
private fun BorrowingCard(
    borrowing: Borrowing,
    today: LocalDate,
    onClick: () -> Unit,
    onTogglePaid: () -> Unit,
    onClearParts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val due = borrowing.dueDate
    val paidOn = borrowing.paidDate
    val partlyPaid = paidOn == null && borrowing.partPaid > 0
    ElevatedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(borrowing.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (borrowing.owedByMe) "You borrowed " else "Borrowed ") + Dates.day(borrowing.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (paidOn != null && borrowing.paidNote != null) {
                    PaidNote(borrowing.paidNote, Modifier.padding(top = 2.dp))
                }
                if (partlyPaid) {
                    Text(
                        "${Money.inr(borrowing.partPaid)} paid · ${Money.inr(borrowing.leftToPay)} left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    // The latest part payment's comment, if it has one.
                    borrowing.partPayments.lastOrNull()?.note?.let { PaidNote(it, Modifier.padding(top = 2.dp)) }
                }
                if (due != null && paidOn == null) {
                    val thisMonth = YearMonth.from(due) == YearMonth.from(today)
                    val overdue = due.isBefore(today)
                    Text(
                        when {
                            overdue -> "Overdue since ${Dates.day(due)}"
                            thisMonth -> "Due ${Dates.day(due)} · this month"
                            else -> "Due ${Dates.day(due)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            overdue -> MaterialTheme.colorScheme.error
                            thisMonth -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                Money.inr(borrowing.amount),
                style = MaterialTheme.typography.titleMedium.merge(Numeric),
                color = if (paidOn != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (paidOn != null) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Paid ${Dates.day(paidOn)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onTogglePaid) { Text("Mark unpaid") }
            } else {
                if (partlyPaid) TextButton(onClick = onClearParts) { Text("Clear payments") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onTogglePaid) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark paid")
                }
            }
        }
    }
}

/** Add a borrowing, or (with [existing]) change or delete one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BorrowingDialog(
    existing: Borrowing?,
    today: LocalDate,
    onSave: (Borrowing) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(existing?.amount?.let(::amountText).orEmpty()) }
    var epochDay by rememberSaveable { mutableLongStateOf(existing?.epochDay ?: today.toEpochDay()) }
    var dueEpochDay by rememberSaveable { mutableStateOf(existing?.dueEpochDay) }
    var owedByMe by rememberSaveable { mutableStateOf(existing?.owedByMe ?: false) }
    var paidNote by rememberSaveable { mutableStateOf(existing?.paidNote.orEmpty()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickDue by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val cleanName = name.trim()
    val value = parseBorrowedAmount(amount)
    val canSave = cleanName.isNotEmpty() && value != null

    fun save() {
        if (value == null || cleanName.isEmpty()) return
        // Editing changes only the form's fields: paid status, paid date and part payments are kept.
        val base = existing ?: Borrowing(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            epochDay = epochDay,
            amount = value,
            createdAt = System.currentTimeMillis(),
        )
        onSave(
            base.copy(
                name = cleanName,
                epochDay = epochDay,
                amount = value,
                dueEpochDay = dueEpochDay,
                owedByMe = owedByMe,
                paidNote = if (base.isPaid) paidNote.trim().ifEmpty { null } else null,
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add due" else "Edit due") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !owedByMe,
                        onClick = { owedByMe = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("They owe me") }
                    SegmentedButton(
                        selected = owedByMe,
                        onClick = { owedByMe = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("I owe them") }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Name") },
                    placeholder = { Text("What it was for") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { text -> amount = text.filter { it.isDigit() || it == '.' || it == ',' }.take(15) },
                    label = { Text("Amount") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    isError = amount.isNotBlank() && value == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                DateField("Borrowed on", LocalDate.ofEpochDay(epochDay), onClick = { pickDate = true })
                DateField(
                    "Due on (optional)",
                    dueEpochDay?.let(LocalDate::ofEpochDay),
                    onClick = { pickDue = true },
                    emptyText = "No due date",
                )
                if (existing?.isPaid == true) PaymentCommentField(paidNote, { paidNote = it })
                if (existing != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::save, enabled = canSave) { Text(if (existing == null) "Add" else "Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDay * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { epochDay = Math.floorDiv(it, MILLIS_PER_DAY) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (pickDue) {
        // Starts on the borrowed day's month when no due date is set yet.
        val state = rememberDatePickerState(initialSelectedDateMillis = (dueEpochDay ?: epochDay) * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { pickDue = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dueEpochDay = Math.floorDiv(it, MILLIS_PER_DAY) }
                    pickDue = false
                }) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (dueEpochDay != null) {
                        TextButton(onClick = {
                            dueEpochDay = null
                            pickDue = false
                        }) { Text("No due date") }
                    }
                    TextButton(onClick = { pickDue = false }) { Text("Cancel") }
                }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete this due?") },
            text = { Text("${existing.name} · ${Money.inr(existing.amount)} on ${Dates.day(existing.date)} will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** An amount as it is typed back into the field: no trailing ".0", no grouping. */
private fun amountText(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toBigDecimal().stripTrailingZeros().toPlainString()
