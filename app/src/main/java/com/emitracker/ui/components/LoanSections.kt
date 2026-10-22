package com.emitracker.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.InputMode
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.ui.theme.LocalBreakdownColors
import com.emitracker.ui.theme.MoneyLarge

// Loan sections shown both on the loan screen and in the shared loan-summary image, so the two
// always say the same thing.

/** Monthly EMI, loan amount, rate and tenure. */
@Composable
fun LoanOverview(plan: LoanPlan) {
    val loan = plan.loan
    val first = plan.installments.first()
    Text("Monthly EMI", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(Money.inr(plan.emi), style = MaterialTheme.typography.headlineMedium.merge(MoneyLarge))
    val extras = buildList {
        if (first.interestGst > 0) add("GST ${Money.inr(first.interestGst)} in month 1, falling as interest reduces")
        if (loan.monthlyCharge > 0) add("${Money.inr(loan.monthlyCharge)} other charges every month")
    }
    if (extras.isNotEmpty()) {
        Text(
            "+ " + extras.joinToString("\n+ "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(8.dp))
    AmountRow("Loan amount", Money.inr(loan.principal))
    AmountRow(
        "Interest rate",
        Money.percent(plan.annualRate) + " p.a.",
        note = if (loan.mode == InputMode.EMI) "Worked out from your EMI" else "Reducing balance",
    )
    AmountRow(
        "Tenure",
        "${plan.installments.size} months",
        note = "${Dates.day(first.dueDate)} – ${Dates.day(plan.installments.last().dueDate)}",
    )
}

/** "Where your money goes": the breakdown bar, its parts and the totals. */
@Composable
fun CostBreakdown(plan: LoanPlan) {
    val colors = LocalBreakdownColors.current
    val charges = plan.processingFee + plan.totalOtherCharges
    Text("Where your money goes", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    BreakdownBar(
        listOf(
            plan.totalPrincipal to colors.principal,
            plan.totalInterest to colors.interest,
            plan.totalGst to colors.gst,
            charges to colors.charges,
        ),
    )
    Spacer(Modifier.height(12.dp))
    AmountRow("Principal", Money.inr(plan.totalPrincipal), dot = colors.principal)
    AmountRow("Interest", Money.inr(plan.totalInterest), dot = colors.interest)
    if (plan.totalGst > 0) {
        val parts = buildList {
            if (plan.totalInterestGst > 0) add("${Money.percent(plan.loan.gstRate)} on interest ${Money.inr(plan.totalInterestGst)}")
            if (plan.processingFeeGst > 0) add("on fee ${Money.inr(plan.processingFeeGst)}")
        }
        AmountRow("GST", Money.inr(plan.totalGst), dot = colors.gst, note = parts.joinToString(" · "))
    }
    if (charges > 0) {
        val parts = buildList {
            if (plan.processingFee > 0) add("Processing fee ${Money.inr(plan.processingFee)} (month 1)")
            if (plan.totalOtherCharges > 0) add("Other ${Money.inr(plan.totalOtherCharges)}")
        }
        AmountRow("Fees & charges", Money.inr(charges), dot = colors.charges, note = parts.joinToString(" · "))
    }
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(8.dp))
    AmountRow("Total you pay", Money.inr(plan.totalPayable), emphasize = true)
    AmountRow("Cost over the loan amount", Money.inr(plan.totalCost), note = "Interest + GST + charges")
    if (plan.effectiveAnnualRate - plan.annualRate > 0.005) {
        AmountRow(
            "Effective rate",
            Money.percent(plan.effectiveAnnualRate) + " p.a.",
            note = "What the loan really costs once GST and charges are included",
        )
    }
}
