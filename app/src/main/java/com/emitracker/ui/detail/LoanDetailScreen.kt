package com.emitracker.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.takeOrElse
import com.emitracker.domain.Dates
import com.emitracker.domain.InputMode
import com.emitracker.domain.Installment
import com.emitracker.domain.InstallmentStatus
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.LoanProgress
import com.emitracker.domain.Money
import com.emitracker.ui.components.AmountRow
import com.emitracker.ui.components.BreakdownBar
import com.emitracker.ui.components.PaidRequest
import com.emitracker.ui.components.PaidRequestDialog
import com.emitracker.ui.components.plural
import com.emitracker.ui.components.Stat
import com.emitracker.ui.theme.LocalBreakdownColors
import com.emitracker.ui.theme.MoneyLarge
import com.emitracker.ui.theme.Motion
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LoanDetailScreen(
    plan: LoanPlan,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetPaid: (numbers: Set<Int>, paid: Boolean) -> Unit,
    /** Share an EMI as an image; null means the next unpaid one. */
    onShare: (installmentNumber: Int?) -> Unit,
) {
    val loan = plan.loan
    val progress = remember(plan, today) { plan.progress(today) }
    val columns = remember(plan) {
        ScheduleColumns(
            showGst = plan.totalInterestGst > 0,
            showCharges = plan.totalOtherCharges > 0,
        )
    }
    val byYear = remember(plan) { plan.installments.groupBy { Dates.financialYear(it.dueDate) } }
    var expanded by rememberSaveable(stateSaver = ExpandedSaver) { mutableStateOf(emptySet<Int>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var paidRequest by remember { mutableStateOf<PaidRequest?>(null) }
    fun request(installment: Installment, markPaid: Boolean) {
        paidRequest = PaidRequest(loan.id, installment.number, markPaid)
    }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(loan.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (loan.lender.isNotBlank()) {
                            Text(
                                loan.lender,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onShare(null) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share EMI details")
                    }
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit loan") }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete loan")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        // Top inset as a modifier (not content padding) so sticky year headers pin below the app bar.
        LazyColumn(
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            item(contentType = "overview") { OverviewCard(plan) }
            item(contentType = "cost") { CostCard(plan) }
            item(contentType = "progress") { ProgressCard(plan, progress, today, onMarkPaid = { request(it, markPaid = true) }) }
            item(contentType = "title") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                    Text("Month-wise schedule", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Amounts rounded to the rupee. Tap a month for the exact split or to mark it paid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            byYear.forEach { (year, rows) ->
                stickyHeader(key = year, contentType = "year") { YearHeader(year, rows, columns) }
                items(rows, key = { it.number }, contentType = { "month" }) { row ->
                    ScheduleRow(
                        row = row,
                        columns = columns,
                        status = plan.status(row, today),
                        isNext = row.number == progress.next?.number,
                        expanded = row.number in expanded,
                        onClick = { expanded = if (row.number in expanded) expanded - row.number else expanded + row.number },
                        onTogglePaid = { request(row, markPaid = !plan.isPaid(row)) },
                        onShare = { onShare(row.number) },
                    )
                }
            }
        }
    }

    paidRequest?.let { pending ->
        PaidRequestDialog(
            plan = plan,
            request = pending,
            today = today,
            onConfirm = { numbers, paid ->
                onSetPaid(numbers, paid)
                paidRequest = null
            },
            onDismiss = { paidRequest = null },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${loan.name}?") },
            text = { Text("This removes the loan and its schedule from the app.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) { content() }
    }
}

@Composable
private fun OverviewCard(plan: LoanPlan) {
    val loan = plan.loan
    val first = plan.installments.first()
    SectionCard {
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
}

@Composable
private fun CostCard(plan: LoanPlan) {
    val colors = LocalBreakdownColors.current
    val charges = plan.processingFee + plan.totalOtherCharges
    SectionCard {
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
}

@Composable
private fun ProgressCard(plan: LoanPlan, progress: LoanProgress, today: LocalDate, onMarkPaid: (Installment) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Repayment", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "${progress.paidCount} of ${progress.totalCount} EMIs paid",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(16.dp))
        Row {
            Stat("Outstanding principal", Money.inr(progress.outstandingPrincipal), Modifier.weight(1f))
            Stat("Left to pay (all-in)", Money.inr(progress.remainingPayable), Modifier.weight(1f))
        }
        if (progress.overdue.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${plural(progress.overdue.size, "EMI")} overdue · ${Money.inr(progress.overdueAmount)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val next = progress.next
        if (next != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Next: ${Money.inr(next.total)}",
                        style = MaterialTheme.typography.bodyLarge.merge(Numeric),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "EMI #${next.number} · ${if (next.dueDate.isBefore(today)) "was due" else "due"} ${Dates.day(next.dueDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                FilledTonalButton(onClick = { onMarkPaid(next) }) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark paid")
                }
            }
        } else {
            Text(
                "Loan closed — all ${progress.totalCount} EMIs paid",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Tap any month below to mark it paid or unpaid.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/** Saves which months are open across rotation and process death. */
private val ExpandedSaver = Saver<Set<Int>, IntArray>(save = { it.toIntArray() }, restore = { it.toSet() })

/**
 * Which optional columns the table needs. GST and fee columns only appear when they recur every
 * month; a one-off processing fee (and its GST) is folded into month 1's total and shown on tap.
 */
private data class ScheduleColumns(val showGst: Boolean, val showCharges: Boolean)

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    style: TextStyle,
    align: TextAlign = TextAlign.End,
) {
    // Shrinks instead of clipping when a big amount meets a narrow screen.
    BasicText(
        text,
        modifier = Modifier
            .weight(weight)
            .padding(start = 3.dp),
        style = style.merge(
            color = style.color.takeOrElse { LocalContentColor.current },
            textAlign = align,
        ),
        maxLines = 1,
        // Each auto-size pass lays the text out several times, so only long amounts get it.
        autoSize = if (text.length > 8) TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp) else null,
    )
}

@Composable
private fun TableRow(
    columns: ScheduleColumns,
    month: @Composable RowScope.() -> Unit,
    principal: String,
    interest: String,
    gst: String,
    charges: String,
    total: String,
    balance: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        month()
        Cell(principal, 1f, style)
        Cell(interest, 0.95f, style)
        if (columns.showGst) Cell(gst, 0.75f, style)
        if (columns.showCharges) Cell(charges, 0.8f, style)
        Cell(total, 1.05f, style)
        Cell(balance, 1.15f, style)
    }
}

@Composable
private fun YearHeader(year: String, rows: List<Installment>, columns: ScheduleColumns) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(year, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    "Principal ${Money.compact(rows.sumOf { it.principal })} · Interest ${Money.compact(rows.sumOf { it.interest })}",
                    style = MaterialTheme.typography.labelSmall.merge(Numeric),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            TableRow(
                columns = columns,
                month = { Cell("Month", 1.1f, style, TextAlign.Start) },
                principal = "Principal",
                interest = "Interest",
                gst = "GST",
                charges = "Fees",
                total = "Total",
                balance = "Balance",
                style = style,
            )
        }
    }
}

@Composable
private fun ScheduleRow(
    row: Installment,
    columns: ScheduleColumns,
    status: InstallmentStatus,
    isNext: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    onTogglePaid: () -> Unit,
    onShare: () -> Unit,
) {
    val paid = status == InstallmentStatus.PAID
    val overdue = status == InstallmentStatus.OVERDUE
    // Colour and dimming fade with the expansion instead of switching on the first frame. Both are
    // read only while drawing, so the animation doesn't recompose the row every frame.
    val background = animateColorAsState(
        when {
            overdue -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            isNext -> MaterialTheme.colorScheme.primaryContainer
            expanded -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surface
        },
        tween(Motion.ROW_MS, easing = Motion.Emphasized),
        label = "rowBackground",
    )
    val rowAlpha = animateFloatAsState(
        if (paid && !expanded) 0.6f else 1f,
        tween(Motion.ROW_MS, easing = Motion.Emphasized),
        label = "rowAlpha",
    )
    val details = remember { MutableTransitionState(expanded) }
    details.targetState = expanded
    // After the user opens a month, bring its details on screen once the expansion settles.
    val bringIntoView = remember { BringIntoViewRequester() }
    var revealWhenOpen by remember { mutableStateOf(false) }
    LaunchedEffect(details.isIdle, details.currentState) {
        if (revealWhenOpen && details.isIdle && details.currentState) {
            revealWhenOpen = false
            bringIntoView.bringIntoView()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .drawBehind { drawRect(background.value) }
            .clickable {
                if (!expanded) revealWhenOpen = true
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val style = MaterialTheme.typography.bodySmall.merge(Numeric)
        val oneOffHidden = (row.fee > 0 && !columns.showCharges) || (row.feeGst > 0 && !columns.showGst)
        TableRow(
            modifier = Modifier.graphicsLayer { alpha = rowAlpha.value },
            columns = columns,
            month = {
                Column(Modifier.weight(1.1f)) {
                    Text(Dates.month(row.dueDate), style = style, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "#${row.number}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (paid) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Paid",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (overdue) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Overdue",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        } else if (isNext) {
                            Text(
                                " next",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (oneOffHidden) {
                            Text(
                                " +fee",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalBreakdownColors.current.charges,
                            )
                        }
                    }
                }
            },
            principal = Money.cell(row.principal, dashIfZero = true),
            interest = Money.cell(row.interest, dashIfZero = true),
            gst = Money.cell(row.gst, dashIfZero = true),
            charges = Money.cell(row.charges, dashIfZero = true),
            total = Money.cell(row.total),
            balance = Money.cell(row.balance),
            style = style,
        )
        AnimatedVisibility(visibleState = details, enter = Motion.expand, exit = Motion.collapse) {
            InstallmentDetail(row, status, onTogglePaid, onShare)
        }
    }
}

@Composable
private fun InstallmentDetail(
    row: Installment,
    status: InstallmentStatus,
    onTogglePaid: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalBreakdownColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
            Text(
                "EMI #${row.number} · due ${Dates.day(row.dueDate)}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                when (status) {
                    InstallmentStatus.PAID -> "Paid"
                    InstallmentStatus.OVERDUE -> "Overdue"
                    InstallmentStatus.UPCOMING -> "Not paid yet"
                },
                style = MaterialTheme.typography.labelLarge,
                color = when (status) {
                    InstallmentStatus.PAID -> MaterialTheme.colorScheme.primary
                    InstallmentStatus.OVERDUE -> MaterialTheme.colorScheme.error
                    InstallmentStatus.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        AmountRow("Principal", Money.inr(row.principal), dot = colors.principal)
        AmountRow("Interest", Money.inr(row.interest), dot = colors.interest)
        AmountRow("EMI (principal + interest)", Money.inr(row.emi))
        if (row.interestGst > 0) AmountRow("GST on interest", Money.inr(row.interestGst), dot = colors.gst)
        if (row.fee > 0) AmountRow("Processing fee", Money.inr(row.fee), dot = colors.charges)
        if (row.feeGst > 0) AmountRow("GST on processing fee", Money.inr(row.feeGst), dot = colors.gst)
        if (row.otherCharge > 0) AmountRow("Other charges", Money.inr(row.otherCharge), dot = colors.charges)
        AmountRow("Total payment", Money.inr(row.total), emphasize = true)
        AmountRow("Principal left after this", Money.inr(row.balance))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
            Spacer(Modifier.weight(1f))
            if (status == InstallmentStatus.PAID) {
                OutlinedButton(onClick = onTogglePaid) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark as unpaid")
                }
            } else {
                FilledTonalButton(onClick = onTogglePaid) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark as paid")
                }
            }
        }
    }
}
