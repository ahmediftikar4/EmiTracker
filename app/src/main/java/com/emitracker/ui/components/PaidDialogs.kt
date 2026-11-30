package com.emitracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.Installment
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.domain.parseBorrowedAmount
import java.time.LocalDate

/** A pending "mark paid / unpaid" request, waiting for the user to confirm. */
data class PaidRequest(val loanId: String, val number: Int, val markPaid: Boolean)

/**
 * Confirms marking one EMI of [plan] as paid or unpaid. [onConfirm] receives every EMI number to
 * change (marking paid can include earlier unpaid EMIs), whether they become paid, and the optional
 * payment comment typed when marking paid. A part payment goes to [onPartPayment] instead.
 */
@Composable
fun PaidRequestDialog(
    plan: LoanPlan,
    request: PaidRequest,
    today: LocalDate,
    onConfirm: (numbers: Set<Int>, paid: Boolean, note: String?) -> Unit,
    onPartPayment: (number: Int, amount: Double, note: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val installment = plan.installments.firstOrNull { it.number == request.number } ?: return onDismiss()
    if (request.markPaid) {
        MarkPaidDialog(
            plan,
            installment,
            onConfirm = { numbers, note -> onConfirm(numbers, true, note) },
            onPartPayment = { amount, note -> onPartPayment(installment.number, amount, note) },
            onDismiss = onDismiss,
        )
    } else {
        MarkUnpaidDialog(plan, installment, today, { onConfirm(setOf(installment.number), false, null) }, onDismiss)
    }
}

/**
 * The "how much" part of a mark-paid dialog: Full amount or Part payment, and for a part payment
 * the amount, which must be more than zero and no more than [left]. [partAmount] is null while
 * paying in full or while the typed amount isn't valid yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentAmountChoice(
    left: Double,
    alreadyPaid: Double,
    part: Boolean,
    onPartChange: (Boolean) -> Unit,
    amountText: String,
    onAmountTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val amount = parseBorrowedAmount(amountText)
    val tooMuch = amount != null && amount > left + 0.005
    Column(modifier) {
        if (alreadyPaid > 0) {
            Text(
                "${Money.inr(alreadyPaid)} paid so far · ${Money.inr(left)} left",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(8.dp))
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !part,
                onClick = { onPartChange(false) },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
            ) { Text(if (alreadyPaid > 0) "Rest" else "Full amount") }
            SegmentedButton(
                selected = part,
                onClick = { onPartChange(true) },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
            ) { Text("Part payment") }
        }
        if (part) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { text -> onAmountTextChange(text.filter { it.isDigit() || it == '.' || it == ',' }.take(15)) },
                label = { Text("Amount paid") },
                prefix = { Text("₹") },
                singleLine = true,
                isError = tooMuch || (amountText.isNotBlank() && amount == null),
                supportingText = {
                    Text(
                        when {
                            tooMuch -> "More than the ${Money.inr(left)} left"
                            amount != null && amount < left - 0.005 -> "${Money.inr(left - amount)} will still be left"
                            amount != null -> "This settles it in full"
                            else -> "Up to ${Money.inr(left)}"
                        },
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The typed part payment if it can be saved: more than zero and no more than [left]. */
fun validPartAmount(amountText: String, left: Double): Double? =
    parseBorrowedAmount(amountText)?.takeIf { it <= left + 0.005 }

/** A payment's comment, shown with the paid status: a small note icon and the text. */
@Composable
fun PaidNote(note: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Edit,
            contentDescription = "Payment comment",
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ready-made comments for a payment, one tap away. */
private val COMMENT_SUGGESTIONS = listOf("Paid in cash", "Paid to my account", "UPI", "Advance payment")

/** Optional comment on a payment ("Paid in cash"), with suggestions that fill it in. */
@Composable
fun PaymentCommentField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.take(80)) },
            label = { Text("Comment (optional)") },
            placeholder = { Text("e.g. paid in cash") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            COMMENT_SUGGESTIONS.forEach { suggestion ->
                SuggestionChip(onClick = { onValueChange(suggestion) }, label = { Text(suggestion) })
            }
        }
    }
}

@Composable
private fun MarkPaidDialog(
    plan: LoanPlan,
    installment: Installment,
    onConfirm: (Set<Int>, note: String?) -> Unit,
    onPartPayment: (amount: Double, note: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val earlier = remember(plan, installment) { plan.unpaidBefore(installment) }
    var includeEarlier by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf("") }
    var part by rememberSaveable { mutableStateOf(false) }
    var partText by rememberSaveable { mutableStateOf("") }
    val left = plan.leftToPay(installment)
    val partAmount = validPartAmount(partText, left)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
        title = { Text("Mark EMI #${installment.number} as paid?") },
        text = {
            // Scrolls when the keyboard leaves little room.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(describe(plan, installment))
                Spacer(Modifier.height(12.dp))
                PaymentAmountChoice(
                    left = left,
                    alreadyPaid = plan.partPaid(installment),
                    part = part,
                    onPartChange = { part = it },
                    amountText = partText,
                    onAmountTextChange = { partText = it },
                )
                // A part payment is for this EMI only.
                if (earlier.isNotEmpty() && !part) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .toggleable(
                                value = includeEarlier,
                                role = Role.Checkbox,
                                onValueChange = { includeEarlier = it },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = includeEarlier, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Also mark ${plural(earlier.size, "earlier unpaid EMI")} " +
                                "(${numbersLabel(earlier.map { it.number })}, " +
                                "${Money.inr(earlier.sumOf(plan::leftToPay))}) as paid",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                PaymentCommentField(note, { note = it })
            }
        },
        confirmButton = {
            TextButton(
                enabled = !part || partAmount != null,
                onClick = {
                    val cleanNote = note.trim().ifEmpty { null }
                    if (part) {
                        partAmount?.let { onPartPayment(it, cleanNote) }
                    } else {
                        val numbers = setOf(installment.number) +
                            if (includeEarlier) earlier.map { it.number } else emptyList()
                        onConfirm(numbers, cleanNote)
                    }
                },
            ) { Text(if (part) "Save payment" else "Mark paid") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MarkUnpaidDialog(
    plan: LoanPlan,
    installment: Installment,
    today: LocalDate,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val becomes = if (installment.dueDate.isBefore(today)) "overdue" else "due"
    val partPaid = plan.partPaid(installment)
    // Only part paid so far: undoing clears those payments rather than "unpaying" the EMI.
    val onlyParts = !plan.isPaid(installment) && partPaid > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
        title = { Text(if (onlyParts) "Clear part payments for EMI #${installment.number}?" else "Mark EMI #${installment.number} as unpaid?") },
        text = {
            Text(
                buildString {
                    append(describe(plan, installment))
                    if (partPaid > 0) append("\n\nThe ${Money.inr(partPaid)} paid in parts will be removed.")
                    append("\n\nThe full amount will count as $becomes again.")
                },
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(if (onlyParts) "Clear" else "Mark unpaid") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun describe(plan: LoanPlan, installment: Installment) =
    "${plan.loan.name}: ${Money.inr(installment.total)} due ${Dates.day(installment.dueDate)}"

fun plural(count: Int, noun: String) = "$count $noun${if (count == 1) "" else "s"}"

/** "#3", "#1–#4" for a consecutive run, otherwise "#1, #3, #6". */
fun numbersLabel(numbers: List<Int>): String {
    val sorted = numbers.sorted()
    return when {
        sorted.size == 1 -> "#${sorted[0]}"
        sorted.last() - sorted.first() == sorted.size - 1 -> "#${sorted.first()}–#${sorted.last()}"
        else -> sorted.joinToString(", ") { "#$it" }
    }
}
