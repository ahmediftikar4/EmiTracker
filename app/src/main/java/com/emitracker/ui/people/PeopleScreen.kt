package com.emitracker.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emitracker.domain.LoanPlan
import com.emitracker.domain.Money
import com.emitracker.domain.Person
import com.emitracker.domain.cleanPersonName
import com.emitracker.domain.isDuplicateName
import com.emitracker.ui.components.plural
import com.emitracker.ui.theme.Numeric
import java.time.LocalDate

/** The People tab: everyone loans can be attached to, with add and delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    people: List<Person>?,
    plans: List<LoanPlan>?,
    today: LocalDate,
    onAdd: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onSharePerson: (String) -> Unit,
    contentInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Person?>(null) }
    val loansByPerson = remember(plans) { plans.orEmpty().groupBy { it.loan.personId } }

    Scaffold(
        contentWindowInsets = contentInsets,
        topBar = { TopAppBar(title = { Text("People") }) },
        floatingActionButton = {
            if (!people.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { adding = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Add person") },
                )
            }
        },
    ) { padding ->
        when {
            people == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            people.isEmpty() -> EmptyPeople(onAdd = { adding = true }, modifier = Modifier.padding(padding))
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(people, key = { it.id }, contentType = { "person" }) { person ->
                    PersonCard(
                        person = person,
                        loans = loansByPerson[person.id].orEmpty(),
                        today = today,
                        onClick = { onOpenPerson(person.id) },
                        onShare = { onSharePerson(person.id) },
                        onDelete = { deleting = person },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (adding) {
        AddPersonDialog(
            people = people.orEmpty(),
            onAdd = { name ->
                onAdd(name)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }

    deleting?.let { person ->
        val count = loansByPerson[person.id].orEmpty().size
        val borrowed = person.borrowings.size
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete ${person.name}?") },
            text = {
                Text(
                    buildString {
                        append("${person.name} will be removed from your list.")
                        when (count) {
                            0 -> {}
                            1 -> append(" Their loan stays in the app, just not attached to anyone.")
                            else -> append(" Their ${plural(count, "loan")} stay in the app, just not attached to anyone.")
                        }
                        if (borrowed > 0) {
                            append(" Their ${plural(borrowed, "due")} (${Money.inr(person.borrowingsTotal)}) will be deleted.")
                        }
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(person.id)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PersonCard(
    person: Person,
    loans: List<LoanPlan>,
    today: LocalDate,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outstanding = remember(loans, today) { loans.sumOf { it.progress(today).outstandingPrincipal } }
    ElevatedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(person.name)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    personSummary(loans.size, outstanding, person.borrowedTotal, person.owedByMeTotal),
                    style = MaterialTheme.typography.bodySmall.merge(Numeric),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (loans.isNotEmpty() || person.borrowings.isNotEmpty()) {
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = "Share ${person.name}'s month", tint = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${person.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "2 loans · ₹50,000 outstanding · ₹3,000 other dues · you owe ₹500", leaving out whatever is zero. */
private fun personSummary(loans: Int, outstanding: Double, borrowed: Double, owedByMe: Double): String {
    val parts = buildList {
        if (loans > 0) add("${plural(loans, "loan")} · ${Money.inr(outstanding, decimals = 0)} outstanding")
        if (borrowed > 0) add("${Money.inr(borrowed, decimals = 0)} other dues")
        if (owedByMe > 0) add("you owe ${Money.inr(owedByMe, decimals = 0)}")
    }
    return parts.joinToString(" · ").ifEmpty { "Nothing attached yet" }
}

/** A circle with the person's initial. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun AddPersonDialog(people: List<Person>, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val clean = cleanPersonName(name)
    val duplicate = clean.isNotEmpty() && isDuplicateName(people, clean)
    val canAdd = clean.isNotEmpty() && !duplicate
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Add, contentDescription = null) },
        title = { Text("Add person") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Name") },
                singleLine = true,
                isError = duplicate,
                supportingText = if (duplicate) ({ Text("$clean is already in your list") }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (canAdd) onAdd(clean) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { onAdd(clean) }, enabled = canAdd) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EmptyPeople(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("No people yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Add the people your loans are for, then attach loans to them or add their other dues.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add a person")
        }
    }
}
