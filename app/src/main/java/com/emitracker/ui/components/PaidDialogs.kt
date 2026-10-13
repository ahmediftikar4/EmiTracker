package com.emitracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.Installment
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import java.time.LocalDate

/** A pending "mark paid / unpaid" request, waiting for the user to confirm. */
data class PaidRequest(val loanId: String, val number: Int, val markPaid: Boolean)

/**
 * Confirms marking one EMI of [plan] as paid or unpaid. [onConfirm] receives every EMI number to
 * change (marking paid can include earlier unpaid EMIs) and whether they become paid.
 */
@Composable
fun PaidRequestDialog(
    plan: LoanPlan,
    request: PaidRequest,
    today: LocalDate,
    onConfirm: (numbers: Set<Int>, paid: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val installment = plan.installments.firstOrNull { it.number == request.number } ?: return onDismiss()
    if (request.markPaid) {
        MarkPaidDialog(plan, installment, { onConfirm(it, true) }, onDismiss)
    } else {
        MarkUnpaidDialog(plan, installment, today, { onConfirm(setOf(installment.number), false) }, onDismiss)
    }
}

@Composable
private fun MarkPaidDialog(
    plan: LoanPlan,
    installment: Installment,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val earlier = remember(plan, installment) { plan.unpaidBefore(installment) }
    var includeEarlier by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
        title = { Text("Mark EMI #${installment.number} as paid?") },
        text = {
            Column {
                Text(describe(plan, installment))
                if (earlier.isNotEmpty()) {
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
                                "${Money.inr(earlier.sumOf { it.total })}) as paid",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val numbers = setOf(installment.number) +
                    if (includeEarlier) earlier.map { it.number } else emptyList()
                onConfirm(numbers)
            }) { Text("Mark paid") }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
        title = { Text("Mark EMI #${installment.number} as unpaid?") },
        text = { Text("${describe(plan, installment)}\n\nIt will count as $becomes again.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Mark unpaid") } },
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
