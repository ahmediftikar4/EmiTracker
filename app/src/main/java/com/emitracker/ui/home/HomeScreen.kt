package com.emitracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.Installment
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.LoanProgress
import com.emitracker.domain.Money
import com.emitracker.ui.Brand
import com.emitracker.ui.components.MadeByFooter
import com.emitracker.ui.components.PaidRequest
import com.emitracker.ui.components.PaidRequestDialog
import com.emitracker.ui.components.Stat
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.MoneyLarge
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    plans: List<LoanPlan>?,
    today: LocalDate,
    onAddLoan: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onSetPaid: (loanId: String, numbers: Set<Int>, paid: Boolean) -> Unit,
    onShare: (loanId: String) -> Unit,
    onAbout: () -> Unit,
) {
    var paidRequest by remember { mutableStateOf<PaidRequest?>(null) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(Brand.APP_NAME) },
                actions = {
                    IconButton(onClick = onAbout) {
                        Icon(Icons.Default.Info, contentDescription = "About ${Brand.APP_NAME}")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (!plans.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAddLoan,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Add loan") },
                )
            }
        },
    ) { padding ->
        when {
            plans == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            plans.isEmpty() -> EmptyState(onAddLoan, onAbout, Modifier.padding(padding))
            else -> LoanList(
                plans = plans,
                today = today,
                onOpenLoan = onOpenLoan,
                onMarkPaid = { plan, installment -> paidRequest = PaidRequest(plan.loan.id, installment.number, true) },
                onShare = onShare,
                onAbout = onAbout,
                padding = padding,
            )
        }
    }

    val pending = paidRequest
    val pendingPlan = plans?.firstOrNull { it.loan.id == pending?.loanId }
    if (pending != null && pendingPlan != null) {
        PaidRequestDialog(
            plan = pendingPlan,
            request = pending,
            today = today,
            onConfirm = { numbers, paid ->
                onSetPaid(pending.loanId, numbers, paid)
                paidRequest = null
            },
            onDismiss = { paidRequest = null },
        )
    }
}

@Composable
private fun LoanList(
    plans: List<LoanPlan>,
    today: LocalDate,
    onOpenLoan: (String) -> Unit,
    onMarkPaid: (LoanPlan, Installment) -> Unit,
    onShare: (String) -> Unit,
    onAbout: () -> Unit,
    padding: PaddingValues,
) {
    // Computed once per data change, not on every recomposition.
    val (active, closed) = remember(plans, today) {
        plans.map { it to it.progress(today) }.partition { !it.second.isClosed }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "summary", contentType = "summary") { SummaryCard(plans, today) }
        if (active.isNotEmpty()) {
            item(key = "active", contentType = "label") { SectionLabel("Active · ${active.size}", Modifier.animateItem()) }
            items(active, key = { it.first.loan.id }, contentType = { "loan" }) { (plan, progress) ->
                LoanCard(
                    plan,
                    progress,
                    today,
                    modifier = Modifier.animateItem(),
                    onClick = { onOpenLoan(plan.loan.id) },
                    onMarkPaid = { onMarkPaid(plan, it) },
                    onShare = { onShare(plan.loan.id) },
                )
            }
        }
        if (closed.isNotEmpty()) {
            item(key = "completed", contentType = "label") { SectionLabel("Completed · ${closed.size}", Modifier.animateItem()) }
            items(closed, key = { it.first.loan.id }, contentType = { "loan" }) { (plan, progress) ->
                LoanCard(
                    plan,
                    progress,
                    today,
                    modifier = Modifier.animateItem(),
                    onClick = { onOpenLoan(plan.loan.id) },
                    onMarkPaid = { onMarkPaid(plan, it) },
                    onShare = { onShare(plan.loan.id) },
                )
            }
        }
        item(key = "footer", contentType = "footer") { MadeByFooter(onClick = onAbout, modifier = Modifier.animateItem()) }
    }
}

@Composable
private fun SummaryCard(plans: List<LoanPlan>, today: LocalDate) {
    val summary = remember(plans, today) { MonthSummary.of(plans, today) }
    val dueThisMonth = summary.dueThisMonth
    val unpaidThisMonth = summary.unpaidThisMonth
    val overdue = summary.overdue
    val outstanding = summary.outstanding
    val remaining = summary.remaining
    val monthName = summary.monthName

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("EMIs in $monthName", style = MaterialTheme.typography.labelLarge)
            Text(
                Money.inr(dueThisMonth.sumOf { it.second.total }),
                style = MaterialTheme.typography.headlineMedium.merge(MoneyLarge),
            )
            Text(
                when {
                    dueThisMonth.isEmpty() -> "Nothing due this month"
                    unpaidThisMonth.isEmpty() -> if (dueThisMonth.size == 1) "Paid" else "All ${dueThisMonth.size} paid"
                    else -> "${Money.inr(unpaidThisMonth.sumOf { it.second.total })} still to pay · " +
                        "${plural(unpaidThisMonth.size, "EMI")} incl. GST"
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (overdue.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${plural(overdue.size, "EMI")} overdue · ${Money.inr(overdue.sumOf { it.total })}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(Modifier.height(12.dp))
            Row {
                Stat(
                    "Outstanding principal",
                    Money.inr(outstanding, decimals = 0),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Stat(
                    "Left to pay (all-in)",
                    Money.inr(remaining, decimals = 0),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

/** Everything the summary card shows, computed in one pass. */
private class MonthSummary(
    val dueThisMonth: List<Pair<LoanPlan, Installment>>,
    val unpaidThisMonth: List<Pair<LoanPlan, Installment>>,
    val overdue: List<Installment>,
    val outstanding: Double,
    val remaining: Double,
    val monthName: String,
) {
    companion object {
        fun of(plans: List<LoanPlan>, today: LocalDate): MonthSummary {
            val thisMonth = YearMonth.from(today)
            val due = plans.flatMap { plan ->
                plan.installments.filter { YearMonth.from(it.dueDate) == thisMonth }.map { plan to it }
            }
            val progress = plans.map { it.progress(today) }
            return MonthSummary(
                dueThisMonth = due,
                unpaidThisMonth = due.filterNot { (plan, installment) -> plan.isPaid(installment) },
                overdue = progress.flatMap { it.overdue },
                outstanding = progress.sumOf { it.outstandingPrincipal },
                remaining = progress.sumOf { it.remainingPayable },
                monthName = thisMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun LoanCard(
    plan: LoanPlan,
    progress: LoanProgress,
    today: LocalDate,
    onClick: () -> Unit,
    onMarkPaid: (Installment) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loan = plan.loan
    val next = progress.next
    val nextOverdue = next != null && next.dueDate.isBefore(today)

    ElevatedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        loan.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            loan.lender.takeIf { it.isNotBlank() },
                            Money.percent(plan.annualRate) + "\u00A0p.a.",
                            "${loan.tenureMonths}\u00A0months",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Money.inr(next?.total ?: plan.emi),
                        style = MaterialTheme.typography.titleMedium.merge(Numeric),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            next == null -> "EMI"
                            nextOverdue -> "overdue"
                            else -> "next EMI"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (nextOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${progress.paidCount} of ${progress.totalCount} paid",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                val (icon, label, tint) = when {
                    next == null -> Triple(Icons.Default.CheckCircle, "Closed", MaterialTheme.colorScheme.primary)
                    progress.overdue.size > 1 -> Triple(
                        Icons.Default.Warning,
                        "${progress.overdue.size} EMIs overdue",
                        MaterialTheme.colorScheme.error,
                    )
                    nextOverdue -> Triple(Icons.Default.Warning, "Overdue since ${Dates.day(next.dueDate)}", MaterialTheme.colorScheme.error)
                    else -> Triple(Icons.Default.DateRange, "Due ${Dates.day(next.dueDate)}", MaterialTheme.colorScheme.primary)
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = tint)
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = tint)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(40.dp)) {
                Text(
                    if (progress.isClosed) "All EMIs paid" else "Outstanding ${Money.inr(progress.outstandingPrincipal, decimals = 0)}",
                    style = MaterialTheme.typography.bodySmall.merge(Numeric),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onShare) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "Share ${loan.name} EMI details",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (next != null) {
                    TextButton(onClick = { onMarkPaid(next) }) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark #${next.number} paid")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onAddLoan: () -> Unit, onAbout: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Default.DateRange,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Text("No loans yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Add a loan with its amount, tenure and interest rate — or just the EMI you pay — " +
                "to see a month-wise split of principal, interest and GST.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = onAddLoan) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add your first loan")
        }
        Spacer(Modifier.height(48.dp))
        MadeByFooter(onClick = onAbout)
    }
}
