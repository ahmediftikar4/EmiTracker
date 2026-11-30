package com.emitracker.ui.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.ui.components.BreakdownBar
import com.emitracker.ui.components.Stat
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.EmiTheme
import com.emitracker.ui.theme.LocalBreakdownColors
import com.emitracker.ui.theme.MoneyLarge
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate

/**
 * Shared image of the whole loan: the loan screen's overview, "where your money goes" and
 * repayment cards, laid out densely so the whole loan fits one phone-screen-shaped (9:16) image.
 */
@Composable
fun LoanSummaryCard(plan: LoanPlan, today: LocalDate, modifier: Modifier = Modifier) {
    EmiTheme(dark = true) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                ShareHeader(plan, "Loan summary")
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Overview(plan)
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(14.dp))
                    MoneyGoes(plan)
                }
                Repayment(plan, today)
                ShareFooter(today)
            }
        }
    }
}

@Composable
private fun Overview(plan: LoanPlan) {
    val first = plan.installments.first()
    Text("Monthly EMI", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(Money.inr(plan.emi), style = MaterialTheme.typography.headlineMedium.merge(MoneyLarge))
    if (first.interestGst > 0) {
        Text(
            "+ GST on interest (${Money.inr(first.interestGst)} in month 1)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(12.dp))
    Row {
        Stat("Loan amount", Money.inr(plan.loan.principal, decimals = 0), Modifier.weight(1f))
        Stat("Interest", Money.percent(plan.annualRate) + " p.a.", Modifier.weight(0.8f))
        Stat("Tenure", "${plan.installments.size} months", Modifier.weight(0.8f))
    }
    Text(
        "${Dates.day(first.dueDate)} – ${Dates.day(plan.installments.last().dueDate)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun MoneyGoes(plan: LoanPlan) {
    val colors = LocalBreakdownColors.current
    val charges = plan.processingFee + plan.totalOtherCharges
    Text("Where your money goes", style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(10.dp))
    BreakdownBar(
        listOf(
            plan.totalPrincipal to colors.principal,
            plan.totalInterest to colors.interest,
            plan.totalGst to colors.gst,
            charges to colors.charges,
        ),
    )
    Spacer(Modifier.height(10.dp))
    val parts = buildList {
        add(Triple("Principal", plan.totalPrincipal, colors.principal))
        add(Triple("Interest", plan.totalInterest, colors.interest))
        if (plan.totalGst > 0) add(Triple("GST", plan.totalGst, colors.gst))
        if (charges > 0) add(Triple("Fees & charges", charges, colors.charges))
    }
    parts.chunked(2).forEach { pair ->
        Row(Modifier.padding(vertical = 4.dp)) {
            pair.forEach { (label, amount, color) -> Legend(label, amount, color, Modifier.weight(1f)) }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
    Row {
        Stat("Total you pay", Money.inr(plan.totalPayable, decimals = 0), Modifier.weight(1f))
        Stat("Cost of loan", Money.inr(plan.totalCost, decimals = 0), Modifier.weight(1f))
        Stat(
            "Effective rate",
            Money.percent(plan.effectiveAnnualRate, decimals = 1) + " p.a.",
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun Legend(label: String, amount: Double, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.inr(amount), style = MaterialTheme.typography.bodyLarge.merge(Numeric), fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun Repayment(plan: LoanPlan, today: LocalDate) {
    val progress = plan.progress(today)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Repayment", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    "${progress.paidCount} of ${progress.totalCount} EMIs paid",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(10.dp))
            Row {
                Stat("Outstanding principal", Money.inr(progress.outstandingPrincipal, decimals = 0), Modifier.weight(1f))
                Stat("Left to pay (all-in)", Money.inr(progress.remainingPayable, decimals = 0), Modifier.weight(1f))
            }
            if (progress.overdue.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${plural(progress.overdue.size, "EMI")} overdue · ${Money.inr(progress.overdueAmount)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val next = progress.next
            Text(
                if (next != null) {
                    val amount = if (plan.partPaid(next) > 0) "${Money.inr(plan.leftToPay(next))} left" else Money.inr(next.total)
                    "Next EMI: $amount · #${next.number} · " +
                        "${if (next.dueDate.isBefore(today)) "was due" else "due"} ${Dates.day(next.dueDate)}"
                } else {
                    "Loan closed: all ${progress.totalCount} EMIs paid"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
