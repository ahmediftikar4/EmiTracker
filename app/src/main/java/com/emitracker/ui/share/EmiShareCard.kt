package com.emitracker.ui.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emitracker.R
import com.emitracker.domain.Dates
import com.emitracker.domain.Installment
import com.emitracker.domain.InstallmentStatus
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.ui.Brand
import com.emitracker.ui.components.AmountRow
import com.emitracker.ui.components.IfSiteBadge
import com.emitracker.ui.components.Stat
import com.emitracker.ui.components.numbersLabel
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.EmiTheme
import com.emitracker.ui.theme.LocalBreakdownColors
import com.emitracker.ui.theme.MoneyLarge
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate

/** Background around the card in the shared image (ifSite's site background). */
val ShareImageBackground = Brand.Obsidian

/**
 * The card that gets shared as an image. Always drawn in the dark theme, whatever theme the
 * sender's phone uses, so every shared image looks the same.
 */
@Composable
fun EmiShareCard(plan: LoanPlan, installment: Installment?, today: LocalDate, modifier: Modifier = Modifier) {
    EmiTheme(dark = true) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                ShareHeader(plan, "EMI reminder")
                if (installment != null) DueSection(plan, installment, today) else ClosedSection(plan)
                SummarySection(plan, today)
                ShareFooter(today)
            }
        }
    }
}

@Composable
internal fun ShareHeader(plan: LoanPlan, label: String) = ShareHeader(label, plan.loan.name, plan.loan.lender)

/** The green band at the top of every share image: app icon, a small [label], [title], [subtitle]. */
@Composable
internal fun ShareHeader(label: String, title: String, subtitle: String = "") {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DueSection(plan: LoanPlan, installment: Installment, today: LocalDate) {
    val colors = LocalBreakdownColors.current
    val status = plan.status(installment, today)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
            "EMI ${installment.number} of ${plan.installments.size}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val partPaid = plan.partPaid(installment).takeIf { status != InstallmentStatus.PAID } ?: 0.0
        // Part paid: the headline is what is left; the breakdown below still shows the whole EMI.
        Text(
            Money.inr(if (partPaid > 0) plan.leftToPay(installment) else installment.total),
            style = MaterialTheme.typography.headlineLarge.merge(MoneyLarge),
        )
        Spacer(Modifier.height(6.dp))
        StatusPill(status, dueLabel(plan, installment, today))

        Spacer(Modifier.height(18.dp))
        Text("Breakdown", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        breakdown(plan, installment).forEach { (label, amount) ->
            val dot = when {
                label == "Principal" -> colors.principal
                label == "Interest" -> colors.interest
                label.startsWith("GST") -> colors.gst
                else -> colors.charges
            }
            AmountRow(label, Money.inr(amount), dot = dot)
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(4.dp))
        AmountRow(
            when {
                status == InstallmentStatus.PAID -> "Total paid"
                // The box below has its own "Total to pay" / "Total due now"; don't repeat the label.
                showTotalDueNow(plan, installment, today) -> "Total for this EMI"
                else -> "Total to pay"
            },
            Money.inr(installment.total),
            emphasize = partPaid == 0.0,
        )
        if (partPaid > 0) {
            AmountRow("Already paid", "−" + Money.inr(partPaid))
            AmountRow("Left to pay", Money.inr(plan.leftToPay(installment)), emphasize = true)
        }
        if (showTotalDueNow(plan, installment, today)) {
            Spacer(Modifier.height(12.dp))
            TotalDueNowBox(plan, installment, today)
        }
    }
}

/** Everything owed right now, when that is more than the EMI above. */
@Composable
private fun TotalDueNowBox(plan: LoanPlan, installment: Installment, today: LocalDate) {
    // When the shared EMI is paid, "others" and "due" are the same EMIs; show them once.
    val others = otherOverdue(plan, installment, today).takeUnless { plan.isPaid(installment) }.orEmpty()
    val due = dueNow(plan, installment, today)
    // Red only when something is actually overdue; otherwise the calm "due" colour of the pill above.
    val anyOverdue = due.any { it.dueDate.isBefore(today) }
    val payBy = due.maxOf { it.dueDate }.takeIf { it.isAfter(today) }
    Surface(
        color = if (anyOverdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = if (anyOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (others.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Also overdue: ${plural(others.size, "EMI")} (${numbersLabel(others.map { it.number })}) · " +
                            Money.inr(others.sumOf(plan::leftToPay)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (payBy == null) "Total due now" else "Total to pay",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (payBy != null) {
                        Text("by ${Dates.day(payBy)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "${plural(due.size, "EMI")} (${numbersLabel(due.map { it.number })})",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    Money.inr(due.sumOf(plan::leftToPay)),
                    style = MaterialTheme.typography.titleLarge.merge(Numeric),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun StatusPill(status: InstallmentStatus, label: String) {
    val (container, content, icon) = when (status) {
        InstallmentStatus.OVERDUE -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.Warning,
        )
        InstallmentStatus.PAID -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Default.CheckCircle,
        )
        InstallmentStatus.UPCOMING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Default.DateRange,
        )
    }
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ClosedSection(plan: LoanPlan) {
    Column(Modifier.padding(20.dp)) {
        Text("All EMIs paid", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "The loan is closed. Last EMI was due ${Dates.day(plan.installments.last().dueDate)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SummarySection(plan: LoanPlan, today: LocalDate) {
    val progress = plan.progress(today)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("Loan summary", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row {
                Stat("Loan amount", Money.inr(plan.loan.principal, decimals = 0), Modifier.weight(1f))
                Stat("EMIs paid", "${progress.paidCount} of ${progress.totalCount}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Stat("Outstanding principal", Money.inr(progress.outstandingPrincipal, decimals = 0), Modifier.weight(1f))
                Stat("Left to pay (all-in)", Money.inr(progress.remainingPayable, decimals = 0), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
internal fun ShareFooter(today: LocalDate) {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Text("Shared from ${Brand.APP_NAME} on ${Dates.day(today)}", style = style, color = color)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Made by", style = style, color = color)
            Spacer(Modifier.width(6.dp))
            IfSiteBadge(size = 13.sp)
            Spacer(Modifier.width(6.dp))
            Text("· ${Brand.DISPLAY_URL}", style = style, color = color)
        }
    }
}
