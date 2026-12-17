package com.emitracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.ScaffoldDefaults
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
import com.emitracker.domain.MonthDue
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
    onSetPaid: (loanId: String, numbers: Set<Int>, paid: Boolean, note: String?) -> Unit,
    onPartPayment: (loanId: String, number: Int, amount: Double, note: String?) -> Unit,
    onShare: (loanId: String) -> Unit,
    onAbout: () -> Unit,
    /** Person id -> name, to label each loan card. */
    personNames: Map<String, String> = emptyMap(),
    contentInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
) {
    var paidRequest by remember { mutableStateOf<PaidRequest?>(null) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = contentInsets,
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
                personNames = personNames,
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

/**
 * Summary card, then active and completed loan cards. Also used for one person's page, which
 * passes their [borrowedTotal] and [monthDue] for the summary card and adds its own rows with
 * [moreItems].
 */
@Composable
internal fun LoanList(
    plans: List<LoanPlan>,
    today: LocalDate,
    onOpenLoan: (String) -> Unit,
    onMarkPaid: (LoanPlan, Installment) -> Unit,
    onShare: (String) -> Unit,
    onAbout: (() -> Unit)?,
    padding: PaddingValues,
    personNames: Map<String, String> = emptyMap(),
    borrowedTotal: Double? = null,
    owedByMeTotal: Double = 0.0,
    monthDue: MonthDue? = null,
    moreItems: LazyListScope.() -> Unit = {},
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
        item(key = "summary", contentType = "summary") { SummaryCard(plans, today, borrowedTotal, monthDue, owedByMeTotal) }
        if (active.isNotEmpty()) {
            item(key = "active", contentType = "label") { SectionLabel("Active · ${active.size}", Modifier.animateItem()) }
            items(active, key = { it.first.loan.id }, contentType = { "loan" }) { (plan, progress) ->
                LoanCard(
                    plan,
                    progress,
                    today,
                    personName = plan.loan.personId?.let(personNames::get),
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
                    personName = plan.loan.personId?.let(personNames::get),
                    modifier = Modifier.animateItem(),
                    onClick = { onOpenLoan(plan.loan.id) },
                    onMarkPaid = { onMarkPaid(plan, it) },
                    onShare = { onShare(plan.loan.id) },
                )
            }
        }
        moreItems()
        if (onAbout != null) {
            item(key = "footer", contentType = "footer") { MadeByFooter(onClick = onAbout, modifier = Modifier.animateItem()) }
        }
    }
}

@Composable
private fun SummaryCard(
    plans: List<LoanPlan>,
    today: LocalDate,
    borrowedTotal: Double? = null,
    monthDue: MonthDue? = null,
    owedByMeTotal: Double = 0.0,
) {
    if (plans.isEmpty() && borrowedTotal != null) {
        BorrowingsSummaryCard(borrowedTotal, monthDue, owedByMeTotal)
        return
    }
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
                    else -> "${Money.inr(unpaidThisMonth.sumOf { (plan, it) -> plan.leftToPay(it) })} still to pay · " +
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
                            "${plural(overdue.size, "EMI")} overdue · ${Money.inr(summary.overdueAmount)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (monthDue != null && monthDue.hasBorrowings) {
                Spacer(Modifier.height(12.dp))
                MonthTotalBox(monthDue)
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
            if (borrowedTotal != null && borrowedTotal > 0) {
                Spacer(Modifier.height(12.dp))
                Row {
                    Stat(
                        "Other dues",
                        Money.inr(borrowedTotal, decimals = 0),
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Stat(
                        "Total with loans",
                        Money.inr(remaining + borrowedTotal, decimals = 0),
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (owedByMeTotal > 0) {
                Spacer(Modifier.height(12.dp))
                OwedByMeRow(theyOwe = remaining + (borrowedTotal ?: 0.0), youOwe = owedByMeTotal)
            }
        }
    }
}

/** The top card for someone with other dues (personal borrowings) but no loans. */
@Composable
private fun BorrowingsSummaryCard(borrowedTotal: Double, monthDue: MonthDue?, owedByMeTotal: Double) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text("Other dues", style = MaterialTheme.typography.labelLarge)
            Text(Money.inr(borrowedTotal), style = MaterialTheme.typography.headlineMedium.merge(MoneyLarge))
            Text(
                if (borrowedTotal > 0) "Still to pay, across the unpaid entries below" else "Nothing left to pay",
                style = MaterialTheme.typography.bodySmall,
            )
            if (owedByMeTotal > 0) {
                Spacer(Modifier.height(12.dp))
                OwedByMeRow(theyOwe = borrowedTotal, youOwe = owedByMeTotal)
            }
            if (monthDue != null && monthDue.hasBorrowings) {
                Spacer(Modifier.height(12.dp))
                MonthTotalBox(monthDue)
            }
        }
    }
}

/** What you owe the person, and the balance once it is set against what they owe you. */
@Composable
private fun OwedByMeRow(theyOwe: Double, youOwe: Double) {
    val net = theyOwe - youOwe
    Row {
        Stat(
            "You owe them",
            Money.inr(youOwe, decimals = 0),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Stat(
            when {
                net > 0.5 -> "Net, they owe you"
                net < -0.5 -> "Net, you owe them"
                else -> "Net"
            },
            if (kotlin.math.abs(net) < 0.5) "All square" else Money.inr(kotlin.math.abs(net), decimals = 0),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/** "To pay in October": this month's EMIs plus the unpaid other dues (borrowings) due by then. */
@Composable
private fun MonthTotalBox(due: MonthDue) {
    val monthName = due.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("To pay in $monthName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        due.emiToPay > 0 -> "EMIs ${Money.inr(due.emiToPay)} + other dues ${Money.inr(due.borrowingsDue)}"
                        due.borrowingsDue > 0 -> "${plural(due.unpaidBorrowings.size + due.overdueBorrowings.size, "other due")} to pay"
                        else -> "Everything paid"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(Money.inr(due.total), style = MaterialTheme.typography.titleLarge.merge(Numeric), fontWeight = FontWeight.Bold)
        }
    }
}

/** Everything the summary card shows, computed in one pass. */
private class MonthSummary(
    val dueThisMonth: List<Pair<LoanPlan, Installment>>,
    val unpaidThisMonth: List<Pair<LoanPlan, Installment>>,
    val overdue: List<Installment>,
    /** Left to pay on [overdue], net of part payments. */
    val overdueAmount: Double,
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
                overdueAmount = progress.sumOf { it.overdueAmount },
                outstanding = progress.sumOf { it.outstandingPrincipal },
                remaining = progress.sumOf { it.remainingPayable },
                monthName = thisMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            )
        }
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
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
    personName: String?,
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
                    if (personName != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                personName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
                        Money.inr(next?.let(plan::leftToPay) ?: plan.emi),
                        style = MaterialTheme.typography.titleMedium.merge(Numeric),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            next == null -> "EMI"
                            nextOverdue -> "overdue"
                            plan.partPaid(next) > 0 -> "left on next EMI"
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
