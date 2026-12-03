package nl.carsharing.app

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nl.carsharing.app.dependencies.appModules
import nl.carsharing.app.navigation.Route
import nl.carsharing.app.navigation.carSharingSavedStateConfig
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.screens.*
import nl.carsharing.app.ui.theme.CarSharingTheme
import org.koin.compose.KoinApplication
import org.koin.dsl.koinConfiguration

@Composable
@Preview
fun App() {
    KoinApplication(configuration = koinConfiguration { modules(appModules) }) {
        AppContent()
    }
}

@Composable
private fun AppContent() {
    CarSharingTheme {
        var loggedIn by rememberSaveable { mutableStateOf(false) }
        var currentTab by rememberSaveable { mutableStateOf(NavigationTab.Search) }
        val authStack = rememberNavBackStack(carSharingSavedStateConfig, Route.Login)
        val tabStacks = mapOf(
            NavigationTab.Search to rememberNavBackStack(carSharingSavedStateConfig, Route.Search),
            NavigationTab.Rides to rememberNavBackStack(carSharingSavedStateConfig, Route.Rides),
            NavigationTab.Account to rememberNavBackStack(carSharingSavedStateConfig, Route.Account),
        )
        // Entry lambdas can outlive a recomposition, so they look up the active stack via this
        val currentStack = { if (loggedIn) tabStacks.getValue(currentTab) else authStack }

        val onTabClick: (NavigationTab) -> Unit = { tab ->
            if (tab == currentTab) {
                val stack = tabStacks.getValue(tab)
                while (stack.size > 1) stack.removeLastOrNull()
            } else {
                currentTab = tab
            }
        }
        val navigate: (Route) -> Unit = { route ->
            val stack = currentStack()
            if (stack.lastOrNull() != route) stack.add(route)
        }
        val goBack: () -> Unit = {
            val stack = currentStack()
            if (stack.size > 1) stack.removeLastOrNull()
            else if (loggedIn && currentTab != NavigationTab.Search) currentTab = NavigationTab.Search
        }

        // Separate stacks, so "back" does not return to login
        val showFirstTab: () -> Unit = {
            while (authStack.size > 1) authStack.removeLastOrNull()
            currentTab = NavigationTab.Search
            loggedIn = true
        }

        val entryProvider = entryProvider<NavKey> {
            entry<Route.Login> {
                LoginScreen(onLoggedIn = showFirstTab, onRegisterClick = { navigate(Route.Register) })
            }
            entry<Route.Register> {
                RegisterScreen(onBack = goBack, onRegistered = showFirstTab)
            }
            entry<Route.Search> {
                HomeScreen(onCarClick = { navigate(Route.CarDetail(it)) }, onTabClick = onTabClick)
            }
            entry<Route.CarDetail> {
                // TODO backend: pass route.carId to CarDetailScreen so it loads that car instead of the sample car
                CarDetailScreen(onBack = goBack, onTabClick = onTabClick)
            }
            entry<Route.Rides> {
                PlaceholderScreen(tab = NavigationTab.Rides, onTabClick = onTabClick)
            }
            entry<Route.Account> {
                PlaceholderScreen(
                    tab = NavigationTab.Account,
                    onTabClick = onTabClick,
                    onMyCarsClick = { navigate(Route.MyCars) }
                )
            }
            entry<Route.MyCars> {
                // TODO: S12 RentalTermsScreen (route + screen) for onRentalTermsClick
                MyCarsScreen(
                    onBack = goBack,
                    onAddCar = { navigate(Route.AddCar) },
                    onEditCar = { navigate(Route.EditCar(it)) },
                    onCostsClick = { navigate(Route.CarCost(it)) },
                    onTabClick = onTabClick
                )
            }
            entry<Route.AddCar> {
                CarFormScreen(
                    onBack = goBack,
                    onCarCreated = {
                        val stack = currentStack()
                        if (stack.lastOrNull() == Route.AddCar) {
                            stack.removeLastOrNull()
                            stack.add(Route.EditCar(it))
                        }
                    },
                    onTabClick = onTabClick
                )
            }
            entry<Route.EditCar> { route ->
                CarFormScreen(
                    carId = route.carId,
                    onBack = goBack,
                    onSaved = goBack,
                    onTabClick = onTabClick
                )
            }
            entry<Route.CarCost> {
                // TODO backend: pass route.carId to CarCostScreen so it loads that car instead of the sample car
                CarCostScreen(onBack = goBack, onTabClick = onTabClick)
            }
        }

        // Every stack is decorated, also when not shown, so its entries are not treated as popped
        // and keep their saved state and ViewModels (android/nav3-recipes multiplestacks)
        // Once logged in the decorators see Login/Register as popped, so their state and ViewModels (with the password) are cleared
        val authEntries = rememberStackEntries(if (loggedIn) emptyList() else authStack, entryProvider)
        val tabEntries = mapOf(
            NavigationTab.Search to rememberStackEntries(tabStacks.getValue(NavigationTab.Search), entryProvider),
            NavigationTab.Rides to rememberStackEntries(tabStacks.getValue(NavigationTab.Rides), entryProvider),
            NavigationTab.Account to rememberStackEntries(tabStacks.getValue(NavigationTab.Account), entryProvider),
        )
        // Search stays below the other tabs, so back on their root goes to Search
        val entries = when {
            !loggedIn -> authEntries
            currentTab == NavigationTab.Search -> tabEntries.getValue(NavigationTab.Search)
            else -> tabEntries.getValue(NavigationTab.Search) + tabEntries.getValue(currentTab)
        }

        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            NavDisplay(
                entries = entries,
                onBack = goBack,
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            )
        }
    }
}

// Own decorators per stack, so the same route in two stacks does not share state or ViewModels
@Composable
private fun rememberStackEntries(
    stack: List<NavKey>,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> = rememberDecoratedNavEntries(
    backStack = stack,
    entryDecorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = entryProvider,
)
