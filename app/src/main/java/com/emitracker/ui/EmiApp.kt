package com.emitracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.emitracker.ui.about.AboutScreen
import com.emitracker.ui.brand.LaunchIntro
import com.emitracker.ui.detail.LoanDetailScreen
import com.emitracker.ui.edit.EditLoanScreen
import com.emitracker.ui.home.HomeScreen
import com.emitracker.ui.people.PeopleScreen
import com.emitracker.ui.people.PersonLoansScreen
import com.emitracker.ui.share.PersonShareCard
import com.emitracker.ui.share.SharePreviewScreen
import com.emitracker.ui.share.ShareScreen
import com.emitracker.ui.share.personReminderText
import com.emitracker.domain.monthDue
import androidx.compose.foundation.layout.fillMaxWidth
import com.emitracker.ui.theme.Motion
import java.time.LocalDate

private object Routes {
    const val HOME = "home"
    const val DETAIL = "loan/{id}"
    const val EDIT = "edit?id={id}"
    const val SHARE = "share/{id}?n={n}"
    const val SUMMARY = "summary/{id}"
    const val ABOUT = "about"
    const val PEOPLE = "people"
    const val PERSON = "person/{id}"
    fun person(id: String) = "person/$id"
    const val PERSON_SHARE = "person/{id}/share"
    fun personShare(id: String) = "person/$id/share"

    /** Top-level destinations shown in the bottom tab bar. */
    val TABS = setOf(HOME, PEOPLE)
    fun detail(id: String) = "loan/$id"
    fun edit(id: String? = null) = if (id == null) "edit" else "edit?id=$id"
    fun summary(id: String) = "summary/$id"
    fun share(id: String, number: Int? = null) = if (number == null) "share/$id" else "share/$id?n=$number"
}

@Composable
fun EmiApp(vm: LoansViewModel = viewModel()) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val personNames = remember(people) { people.orEmpty().associate { it.id to it.name } }
    val nav = rememberNavController()
    val currentEntry by nav.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    // Tab screens leave room at the bottom for the tab bar drawn over them.
    val tabInsets = WindowInsets.safeDrawing.add(WindowInsets(bottom = TAB_BAR_HEIGHT))
    val today = remember { LocalDate.now() }
    // The ifSite badge reveal plays once per app start (not on rotation or when coming back).
    var showIntro by rememberSaveable { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        // Opaque backdrop: nothing from the window shows through while screens cross.
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        // Switching tabs fades through; everything else slides (Motion).
        enterTransition = { if (isTabSwitch()) tabEnter else Motion.screenEnter(this) },
        exitTransition = { if (isTabSwitch()) tabExit else Motion.screenExit(this) },
        popEnterTransition = { if (isTabSwitch()) tabEnter else Motion.screenPopEnter(this) },
        popExitTransition = { if (isTabSwitch()) tabExit else Motion.screenPopExit(this) },
    ) {
        screen(nav, Routes.HOME) { _, go ->
            HomeScreen(
                plans = plans,
                today = today,
                onAddLoan = { go.to(Routes.edit()) },
                onOpenLoan = { go.to(Routes.detail(it)) },
                onSetPaid = vm::setPaid,
                onPartPayment = vm::addPartPayment,
                onShare = { go.to(Routes.share(it)) },
                onAbout = { go.to(Routes.ABOUT) },
                personNames = personNames,
                contentInsets = tabInsets,
            )
        }

        screen(nav, Routes.PEOPLE) { _, go ->
            PeopleScreen(
                people = people,
                plans = plans,
                today = today,
                onAdd = vm::addPerson,
                onDelete = vm::deletePerson,
                onOpenPerson = { go.to(Routes.person(it)) },
                onSharePerson = { go.to(Routes.personShare(it)) },
                contentInsets = tabInsets,
            )
        }

        screen(nav, Routes.PERSON, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry, go ->
            val id = entry.arguments?.getString("id")
            val person = people?.firstOrNull { it.id == id } ?: return@screen
            PersonLoansScreen(
                person = person,
                plans = plans.orEmpty().filter { it.loan.personId == person.id },
                today = today,
                onBack = go::back,
                onOpenLoan = { go.to(Routes.detail(it)) },
                onSetPaid = vm::setPaid,
                onPartPayment = vm::addPartPayment,
                onShare = { go.to(Routes.share(it)) },
                onSaveBorrowing = { vm.saveBorrowing(person.id, it) },
                onDeleteBorrowing = { vm.deleteBorrowing(person.id, it) },
                onSetBorrowingPaid = { id, paid, note -> vm.setBorrowingPaid(person.id, id, paid, note) },
                onBorrowingPartPayment = { id, amount, note -> vm.addBorrowingPartPayment(person.id, id, amount, note) },
                onSharePerson = { go.to(Routes.personShare(person.id)) },
            )
        }

        screen(nav, Routes.PERSON_SHARE, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry, go ->
            val person = people?.firstOrNull { it.id == entry.arguments?.getString("id") } ?: return@screen
            val personPlans = plans.orEmpty().filter { it.loan.personId == person.id }
            val due = remember(personPlans, person, today) { monthDue(personPlans, person.borrowings, today) }
            SharePreviewScreen(
                title = "Share ${person.name}'s month",
                caption = { personReminderText(person, due) },
                onBack = go::back,
            ) {
                PersonShareCard(person, due, today, Modifier.fillMaxWidth())
            }
        }

        screen(nav, Routes.DETAIL, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry, go ->
            val id = entry.arguments?.getString("id")
            // Briefly null right after a new loan is saved, before the list catches up.
            val plan = plans?.firstOrNull { it.loan.id == id } ?: return@screen
            LoanDetailScreen(
                plan = plan,
                today = today,
                onBack = go::back,
                onEdit = { go.to(Routes.edit(plan.loan.id)) },
                onDelete = {
                    go.ifCurrent {
                        vm.delete(plan.loan.id)
                        nav.popBackStack(Routes.HOME, inclusive = false)
                    }
                },
                onSetPaid = { numbers, paid, note -> vm.setPaid(plan.loan.id, numbers, paid, note) },
                onPartPayment = { number, amount, note -> vm.addPartPayment(plan.loan.id, number, amount, note) },
                onShare = { number -> go.to(Routes.share(plan.loan.id, number)) },
                onShareLoan = { go.to(Routes.summary(plan.loan.id)) },
                personName = plan.loan.personId?.let(personNames::get),
            )
        }

        screen(nav, Routes.SUMMARY, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry, go ->
            val plan = plans?.firstOrNull { it.loan.id == entry.arguments?.getString("id") } ?: return@screen
            ShareScreen(plan = plan, installmentNumber = null, today = today, onBack = go::back, loanSummary = true)
        }

        screen(nav, Routes.ABOUT) { _, go ->
            AboutScreen(
                onBack = go::back,
                today = today,
                exportBackup = vm::exportBackup,
                previewImport = vm::previewImport,
                applyImport = vm::applyImport,
            )
        }

        screen(
            nav,
            Routes.SHARE,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("n") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry, go ->
            val plan = plans?.firstOrNull { it.loan.id == entry.arguments?.getString("id") } ?: return@screen
            ShareScreen(
                plan = plan,
                installmentNumber = entry.arguments?.getString("n")?.toIntOrNull(),
                today = today,
                onBack = go::back,
            )
        }

        screen(
            nav,
            Routes.EDIT,
            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry, go ->
            val id = entry.arguments?.getString("id")
            if (id != null && plans == null) return@screen
            val existing = plans?.firstOrNull { it.loan.id == id }?.loan
            EditLoanScreen(
                existing = existing,
                people = people.orEmpty(),
                onBack = go::back,
                onSave = { loan ->
                    go.ifCurrent {
                        // Only keep a link to someone who is still in the People list.
                        val linked = loan.copy(personId = loan.personId?.takeIf { id -> people.orEmpty().any { it.id == id } })
                        vm.save(linked)
                        nav.popBackStack()
                        if (existing == null) nav.navigate(Routes.detail(loan.id))
                    }
                },
            )
        }
    }
    AnimatedVisibility(
        visible = currentRoute in Routes.TABS,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        TabBar(currentRoute, onSelect = { nav.selectTab(it) })
    }
    LaunchIntro(visible = showIntro, onFinished = { showIntro = false })
    }
}

/**
 * Navigation actions for one screen. They only act while that screen is the one on top, so a
 * double tap, or a tap on a screen that is already animating away, can't navigate twice (for
 * example popping the home screen too and leaving a blank app).
 */
private class ScreenNav(private val nav: NavHostController, private val entry: NavBackStackEntry) {
    private val isCurrent: Boolean get() = nav.currentBackStackEntry?.id == entry.id

    fun ifCurrent(action: () -> Unit) {
        if (isCurrent) action()
    }

    fun to(route: String) = ifCurrent { nav.navigate(route) }

    fun back() = ifCurrent { if (nav.previousBackStackEntry != null) nav.popBackStack() }
}

private fun NavGraphBuilder.screen(
    nav: NavHostController,
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry, ScreenNav) -> Unit,
) = composable(route, arguments) { entry ->
    val go = remember(entry) { ScreenNav(nav, entry) }
    val current by nav.currentBackStackEntryAsState()
    // The system back gesture and back button do exactly what the top-left arrow does, with the
    // same animation, rather than Android's finger-scrubbed predictive back, so going back looks
    // the same however it is triggered. The home screen leaves back to the system, so it still
    // closes the app normally.
    BackHandler(enabled = current?.id == entry.id && nav.previousBackStackEntry != null) { go.back() }
    content(entry, go)
}

/**
 * Switches to a tab, keeping Loans as the one screen under it so back from any tab leaves the app
 * from Loans. It reads where the app is at the moment of the tap: Compose can hold on to an old
 * click handler, so a route captured during composition may be stale, and a tap that wrongly
 * thinks it is already on that tab does nothing.
 */
private fun NavHostController.selectTab(route: String) {
    if (currentDestination?.route == route) return
    if (route == Routes.HOME) {
        popBackStack(Routes.HOME, inclusive = false)
    } else {
        navigate(route) {
            popUpTo(Routes.HOME)
            launchSingleTop = true
        }
    }
}

private val TAB_BAR_HEIGHT = 80.dp
private val tabEnter = fadeIn(tween(220, delayMillis = 90))
private val tabExit = fadeOut(tween(90))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
    initialState.destination.route in Routes.TABS && targetState.destination.route in Routes.TABS

/** Loans | People. */
@Composable
private fun TabBar(currentRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = currentRoute == Routes.HOME,
            onClick = { onSelect(Routes.HOME) },
            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
            label = { Text("Loans") },
        )
        NavigationBarItem(
            selected = currentRoute == Routes.PEOPLE,
            onClick = { onSelect(Routes.PEOPLE) },
            icon = { Icon(Icons.Default.Person, contentDescription = null) },
            label = { Text("People") },
        )
    }
}
