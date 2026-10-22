package com.emitracker.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Dates
import com.emitracker.domain.InputMode
import com.emitracker.domain.Loan
import com.emitracker.domain.Person
import com.emitracker.domain.LoanCalculator
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.domain.round2
import com.emitracker.ui.components.numbersLabel
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate
import java.util.UUID

internal const val MILLIS_PER_DAY = 86_400_000L
private val DECIMAL = Regex("""^\d{0,12}(\.\d{0,4})?$""")
private val INTEGER = Regex("""^\d{0,3}$""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLoanScreen(
    existing: Loan?,
    onBack: () -> Unit,
    onSave: (Loan) -> Unit,
    today: LocalDate = LocalDate.now(),
    /** People the loan can be attached to (from the People tab). */
    people: List<Person> = emptyList(),
) {
    var form by rememberSaveable(existing?.id, stateSaver = LoanForm.Saver) {
        mutableStateOf(LoanForm.from(existing, today))
    }
    var showAllErrors by rememberSaveable { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    /** A new loan waiting for the "were the past EMIs already paid?" answer. */
    var askAboutPastEmis by remember { mutableStateOf<Loan?>(null) }
    val id = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable(existing?.id) { existing?.createdAt ?: System.currentTimeMillis() }

    val errors = form.validate()
    val preview: LoanPlan? = form.toLoan(id, createdAt, requireName = false)?.let(LoanCalculator::plan)

    /** Errors for required fields only appear once the user has tried to save. */
    fun shown(error: String?, value: String) = error?.takeIf { showAllErrors || value.isNotBlank() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Add loan" else "Edit loan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            PreviewBar(
                plan = preview,
                hint = if (form.principal.isBlank() || form.tenure.isBlank() ||
                    (if (form.mode == InputMode.RATE) form.rate else form.emi).isBlank()
                ) {
                    "Enter amount, tenure and ${if (form.mode == InputMode.RATE) "rate" else "EMI"} to see the breakdown"
                } else {
                    "Fix the highlighted field to see the breakdown"
                },
                mode = form.mode,
                onSave = {
                    val loan = form.toLoan(id, createdAt)
                    when {
                        loan == null -> showAllErrors = true
                        // Keep what was marked paid; drop marks beyond a shortened tenure.
                        existing != null -> onSave(
                            loan.copy(
                                paidInstallments = existing.paidInstallments.orEmpty()
                                    .filter { it <= loan.tenureMonths }.toSet(),
                            ),
                        )
                        LoanCalculator.plan(loan)?.dueBefore(today).isNullOrEmpty() ->
                            onSave(loan.copy(paidInstallments = emptySet()))
                        else -> askAboutPastEmis = loan
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SectionTitle("Loan")
            OutlinedTextField(
                value = form.name,
                onValueChange = { form = form.copy(name = it.take(60)) },
                label = { Text("Loan name") },
                placeholder = { Text("e.g. Phone EMI, Home loan") },
                isError = showAllErrors && errors.name != null,
                supportingText = (if (showAllErrors) errors.name else null)?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.lender,
                onValueChange = { form = form.copy(lender = it.take(60)) },
                label = { Text("Lender (optional)") },
                placeholder = { Text("e.g. HDFC credit card") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            PersonPicker(
                people = people,
                selectedId = form.personId,
                onSelect = { form = form.copy(personId = it) },
            )
            NumberField(
                value = form.principal,
                onValueChange = { form = form.copy(principal = it) },
                label = "Loan amount",
                prefix = "₹",
                error = shown(errors.principal, form.principal),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    value = form.tenure,
                    onValueChange = { form = form.copy(tenure = it) },
                    label = "Tenure",
                    suffix = "months",
                    integer = true,
                    error = shown(errors.tenure, form.tenure),
                    modifier = Modifier.weight(1f),
                )
                DateField(
                    label = "First EMI on",
                    date = form.firstEmiDate,
                    onClick = { pickDate = true },
                    modifier = Modifier.weight(1.2f),
                )
            }

            SectionTitle("I know the…")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = form.mode == InputMode.RATE,
                    onClick = { form = form.switchMode(InputMode.RATE, preview) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("Interest rate") }
                SegmentedButton(
                    selected = form.mode == InputMode.EMI,
                    onClick = { form = form.switchMode(InputMode.EMI, preview) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Monthly EMI") }
            }
            Spacer(Modifier.height(4.dp))
            when (form.mode) {
                InputMode.RATE -> NumberField(
                    value = form.rate,
                    onValueChange = { form = form.copy(rate = it) },
                    label = "Interest rate",
                    suffix = "% p.a.",
                    error = shown(errors.rate, form.rate),
                    hint = preview?.let { "EMI works out to ${Money.inr(it.emi)} a month" }
                        ?: "Yearly rate, reducing balance",
                )
                InputMode.EMI -> NumberField(
                    value = form.emi,
                    onValueChange = { form = form.copy(emi = it) },
                    label = "Monthly EMI (without GST)",
                    prefix = "₹",
                    error = shown(errors.emi, form.emi),
                    hint = preview?.let { "Interest rate works out to ${Money.percent(it.annualRate)} p.a." }
                        ?: "Principal + interest, as shown on your statement",
                )
            }

            SectionTitle("GST & charges")
            SwitchRow(
                title = "Charge GST on interest",
                subtitle = "Usually yes for credit-card and shopping EMIs; no for bank home or car loans",
                checked = form.gstOnInterest,
                onCheckedChange = { form = form.copy(gstOnInterest = it) },
            )
            NumberField(
                value = form.gstRate,
                onValueChange = { form = form.copy(gstRate = it) },
                label = "GST rate",
                suffix = "%",
                error = shown(errors.gstRate, form.gstRate),
                hint = "Applied to interest (if on) and the processing fee",
            )
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    value = form.fee,
                    onValueChange = { form = form.copy(fee = it) },
                    label = "Processing fee",
                    prefix = if (form.feeIsPercent) null else "₹",
                    suffix = if (form.feeIsPercent) "%" else null,
                    error = errors.fee,
                    hint = "One-time + GST, in month 1",
                    modifier = Modifier.weight(1f),
                )
                SingleChoiceSegmentedButtonRow(Modifier.width(112.dp).padding(top = 8.dp)) {
                    SegmentedButton(
                        selected = !form.feeIsPercent,
                        onClick = { form = form.copy(feeIsPercent = false) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = {},
                    ) { Text("₹") }
                    SegmentedButton(
                        selected = form.feeIsPercent,
                        onClick = { form = form.copy(feeIsPercent = true) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = {},
                    ) { Text("%") }
                }
            }
            NumberField(
                value = form.monthlyCharge,
                onValueChange = { form = form.copy(monthlyCharge = it) },
                label = "Other monthly charges (optional)",
                prefix = "₹",
                error = errors.monthlyCharge,
                hint = "Insurance, platform fee, etc. — added to every month",
                imeAction = ImeAction.Done,
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    askAboutPastEmis?.let { loan ->
        val pastDue = LoanCalculator.plan(loan)?.dueBefore(today).orEmpty()
        AlertDialog(
            onDismissRequest = { askAboutPastEmis = null },
            title = { Text("Already paid ${plural(pastDue.size, "EMI")}?") },
            text = {
                Text(
                    "This loan started before today, so ${numbersLabel(pastDue.toList())} " +
                        "${if (pastDue.size == 1) "was" else "were"} due already. " +
                        "Mark ${if (pastDue.size == 1) "it" else "them"} as paid? You can change this later in the schedule.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askAboutPastEmis = null
                    onSave(loan.copy(paidInstallments = pastDue))
                }) { Text("Yes, mark paid") }
            },
            dismissButton = {
                TextButton(onClick = {
                    askAboutPastEmis = null
                    onSave(loan.copy(paidInstallments = emptySet()))
                }) { Text("No, leave unpaid") }
            },
        )
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = form.firstEmiEpochDay * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        form = form.copy(firstEmiEpochDay = Math.floorDiv(it, MILLIS_PER_DAY))
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/**
 * Switching between "rate" and "EMI" carries the calculated value across, so the user
 * can enter one and see/adjust the other without retyping.
 */
private fun LoanForm.switchMode(target: InputMode, preview: LoanPlan?): LoanForm {
    if (target == mode) return this
    return when (target) {
        InputMode.EMI -> copy(mode = target, emi = emi.ifBlank { preview?.emi?.toInput().orEmpty() })
        InputMode.RATE -> copy(mode = target, rate = rate.ifBlank { preview?.annualRate?.let { round2(it).toInput() }.orEmpty() })
    }
}

@Composable
private fun PreviewBar(plan: LoanPlan?, hint: String, mode: InputMode, onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (plan == null) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        if (mode == InputMode.RATE) {
                            "EMI ${Money.inr(plan.emi)}"
                        } else {
                            "Rate ${Money.percent(plan.annualRate)} p.a."
                        },
                        style = MaterialTheme.typography.titleMedium.merge(Numeric),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Total ${Money.inr(plan.totalPayable, decimals = 0)} · interest ${Money.inr(plan.totalInterest, decimals = 0)}" +
                            if (plan.totalGst > 0) " · GST ${Money.inr(plan.totalGst, decimals = 0)}" else "",
                        style = MaterialTheme.typography.bodySmall.merge(Numeric),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Button(onClick = onSave) { Text("Save") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    prefix: String? = null,
    suffix: String? = null,
    error: String? = null,
    hint: String? = null,
    integer: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.matches(if (integer) INTEGER else DECIMAL)) onValueChange(it) },
        label = { Text(label) },
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.merge(Numeric),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = imeAction,
        ),
        modifier = modifier,
    )
}

@Composable
internal fun DateField(
    label: String,
    date: LocalDate?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown when [date] is null. */
    emptyText: String = "",
) {
    val text = date?.let(Dates::day) ?: emptyText
    Box(modifier) {
        OutlinedTextField(
            value = text,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
            singleLine = true,
            // The overlay below speaks for the whole field.
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
        )
        // A read-only text field swallows taps, so catch them with an overlay.
        Box(
            Modifier
                .matchParentSize()
                .clickable(onClickLabel = "Change date", role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "$label $text" },
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Who the loan is for: "Not attached" (the default) or anyone from the People tab. A person who has
 * since been deleted shows as not attached.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonPicker(people: List<Person>, selectedId: String?, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = people.firstOrNull { it.id == selectedId }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = selected?.name ?: "Not attached",
            onValueChange = {},
            readOnly = true,
            label = { Text("Person (optional)") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            supportingText = if (people.isEmpty()) ({ Text("Add people in the People tab to attach loans to them") }) else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Not attached") },
                onClick = {
                    onSelect(null)
                    open = false
                },
            )
            people.forEach { person ->
                DropdownMenuItem(
                    text = { Text(person.name) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    onClick = {
                        onSelect(person.id)
                        open = false
                    },
                )
            }
        }
    }
}
