package com.emitracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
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
import com.emitracker.ui.share.ShareScreen
import com.emitracker.ui.theme.Motion
import java.time.LocalDate

private object Routes {
    const val HOME = "home"
    const val DETAIL = "loan/{id}"
    const val EDIT = "edit?id={id}"
    const val SHARE = "share/{id}?n={n}"
    const val SUMMARY = "summary/{id}"
    const val ABOUT = "about"
    fun detail(id: String) = "loan/$id"
    fun edit(id: String? = null) = if (id == null) "edit" else "edit?id=$id"
    fun summary(id: String) = "summary/$id"
    fun share(id: String, number: Int? = null) = if (number == null) "share/$id" else "share/$id?n=$number"
}

@Composable
fun EmiApp(vm: LoansViewModel = viewModel()) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val nav = rememberNavController()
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
        enterTransition = Motion.screenEnter,
        exitTransition = Motion.screenExit,
        popEnterTransition = Motion.screenPopEnter,
        popExitTransition = Motion.screenPopExit,
    ) {
        screen(nav, Routes.HOME) { _, go ->
            HomeScreen(
                plans = plans,
                today = today,
                onAddLoan = { go.to(Routes.edit()) },
                onOpenLoan = { go.to(Routes.detail(it)) },
                onSetPaid = vm::setPaid,
                onShare = { go.to(Routes.share(it)) },
                onAbout = { go.to(Routes.ABOUT) },
            )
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
                onSetPaid = { numbers, paid -> vm.setPaid(plan.loan.id, numbers, paid) },
                onShare = { number -> go.to(Routes.share(plan.loan.id, number)) },
                onShareLoan = { go.to(Routes.summary(plan.loan.id)) },
            )
        }

        screen(nav, Routes.SUMMARY, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry, go ->
            val plan = plans?.firstOrNull { it.loan.id == entry.arguments?.getString("id") } ?: return@screen
            ShareScreen(plan = plan, installmentNumber = null, today = today, onBack = go::back, loanSummary = true)
        }

        screen(nav, Routes.ABOUT) { _, go ->
            AboutScreen(onBack = go::back, today = today)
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
                onBack = go::back,
                onSave = { loan ->
                    go.ifCurrent {
                        vm.save(loan)
                        nav.popBackStack()
                        if (existing == null) nav.navigate(Routes.detail(loan.id))
                    }
                },
            )
        }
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
