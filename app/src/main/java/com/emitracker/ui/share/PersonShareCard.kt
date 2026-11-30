package com.emitracker.ui.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Borrowing
import com.emitracker.domain.Installment
import com.emitracker.domain.InstallmentStatus
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.domain.MonthDue
import com.emitracker.domain.Person
import com.emitracker.ui.components.AmountRow
import com.emitracker.ui.components.numbersLabel
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.EmiTheme
import com.emitracker.ui.theme.LocalBreakdownColors
import com.emitracker.ui.theme.MoneyLarge
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * One person's share image for the month: the breakdown of every EMI of theirs due this month (as
 * in the EMI reminder image), the other dues (personal borrowings) due this month, and the total of both.
 * Always drawn in the dark theme, like the other share images.
 */
@Composable
fun PersonShareCard(person: Person, due: MonthDue, today: LocalDate, modifier: Modifier = Modifier) {
    EmiTheme(dark = true) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                ShareHeader("Monthly reminder · ${monthLabel(due.month)}", person.name)
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(
                        "To pay in ${monthName(due.month)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(Money.inr(due.total), style = MaterialTheme.typography.headlineLarge.merge(MoneyLarge))
                    Text(
                        totalParts(due),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    due.emis.forEach { (plan, installment) ->
                        Spacer(Modifier.height(18.dp))
                        EmiBlock(plan, installment, today)
                    }
                    if (due.overdue.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        OverdueBox(due)
                    }
                    if (due.hasBorrowings) {
                        Spacer(Modifier.height(18.dp))
                        BorrowingsBlock(due)
                    }
                    if (due.emiToPay > 0 && due.borrowingsDue > 0) {
                        Spacer(Modifier.height(14.dp))
                        GrandTotalBox(due)
                    }
                }
                ShareFooter(today)
            }
        }
    }
}

@Composable
private fun EmiBlock(plan: LoanPlan, installment: Installment, today: LocalDate) {
    val colors = LocalBreakdownColors.current
    val status = plan.status(installment, today)
    Text(plan.loan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text(
        listOfNotNull("EMI ${installment.number} of ${plan.installments.size}", plan.loan.lender.takeIf { it.isNotBlank() })
            .joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(6.dp))
    StatusPill(status, dueLabel(plan, installment, today))
    Spacer(Modifier.height(6.dp))
    breakdown(plan, installment).forEach { (label, amount) ->
        val dot = when {
            label == "Principal" -> colors.principal
            label == "Interest" -> colors.interest
            label.startsWith("GST") -> colors.gst
            else -> colors.charges
        }
        AmountRow(label, Money.inr(amount), dot = dot)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    val partPaid = plan.partPaid(installment).takeIf { status != InstallmentStatus.PAID } ?: 0.0
    AmountRow(
        if (status == InstallmentStatus.PAID) "Paid" else "EMI total",
        Money.inr(installment.total),
        emphasize = partPaid == 0.0,
    )
    if (partPaid > 0) {
        AmountRow("Already paid", "−" + Money.inr(partPaid))
        AmountRow("Left to pay", Money.inr(plan.leftToPay(installment)), emphasize = true)
    }
}

/** Unpaid EMIs from earlier months, which are part of the total. */
@Composable
private fun OverdueBox(due: MonthDue) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Overdue from earlier months · included in the total", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(4.dp))
            due.overdue.groupBy({ it.first }, { it.second }).forEach { (plan, installments) ->
                Row {
                    Text(
                        "${plan.loan.name} · ${plural(installments.size, "EMI")} (${numbersLabel(installments.map { it.number })})",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(Money.inr(installments.sumOf(plan::leftToPay)), style = MaterialTheme.typography.bodyMedium.merge(Numeric))
                }
            }
        }
    }
}

@Composable
private fun BorrowingsBlock(due: MonthDue) {
    val dot = LocalBreakdownColors.current.charges
    Text("Other dues", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    // Still owed from earlier months first, then this month's. Paid ones are listed but not counted.
    // Part paid ones show what is left, with how much was paid already.
    fun partNote(b: Borrowing) =
        if (!b.isPaid && b.partPaid > 0) "${Money.inr(b.partPaid)} of ${Money.inr(b.amount)} paid" else null
    due.overdueBorrowings.forEach { b ->
        AmountRow(b.name, Money.inr(b.leftToPay), dot = dot, note = listOfNotNull("Overdue", partNote(b)).joinToString(" · "))
    }
    due.borrowings.forEach { b ->
        AmountRow(
            b.name,
            Money.inr(if (b.isPaid) b.amount else b.leftToPay),
            dot = dot,
            note = if (b.isPaid) "Paid" else partNote(b),
        )
    }
    if (due.overdueBorrowings.size + due.borrowings.size > 1 || due.borrowings.any { it.isPaid }) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AmountRow("Other dues to pay", Money.inr(due.borrowingsDue), emphasize = true)
    }
}

/** EMIs + borrowings = total, at the end of the image. */
@Composable
private fun GrandTotalBox(due: MonthDue) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            SumRow("EMIs", due.emiToPay)
            SumRow("Other dues", due.borrowingsDue)
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.2f))
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Total to pay in ${monthName(due.month)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(Money.inr(due.total), style = MaterialTheme.typography.titleLarge.merge(Numeric), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SumRow(label: String, amount: Double) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(Money.inr(amount), style = MaterialTheme.typography.bodyMedium.merge(Numeric))
    }
}

/** "1 EMI ₹A + 2 other dues ₹B", "Nothing due this month", and so on. */
private fun totalParts(due: MonthDue): String {
    val unpaidEmis = due.unpaidEmis.size + due.overdue.size
    val parts = buildList {
        if (unpaidEmis > 0) add("${plural(unpaidEmis, "EMI")} ${Money.inr(due.emiToPay)}")
        val unpaidDues = due.unpaidBorrowings.size + due.overdueBorrowings.size
        if (unpaidDues > 0) add("${plural(unpaidDues, "other due")} ${Money.inr(due.borrowingsDue)}")
    }
    return when {
        parts.isNotEmpty() -> parts.joinToString(" + ")
        due.emis.isNotEmpty() || due.borrowings.isNotEmpty() -> "All paid for ${monthName(due.month)}"
        else -> "Nothing due in ${monthName(due.month)}"
    }
}

/** Caption sent with the image: who, which month, how much to pay. */
fun personReminderText(person: Person, due: MonthDue): String =
    if (due.total > 0) {
        "${person.name} · ${monthLabel(due.month)} · ${Money.inr(due.total)} to pay"
    } else {
        "${person.name} · ${monthLabel(due.month)} · nothing to pay"
    }

private fun monthName(month: YearMonth) = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

private fun monthLabel(month: YearMonth) = "${monthName(month)} ${month.year}"
