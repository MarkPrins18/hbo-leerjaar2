package nl.carsharing.app

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nl.carsharing.app.di.appModules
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
        val backStack = rememberNavBackStack(carSharingSavedStateConfig, Route.Login)

        val onTabClick: (NavigationTab) -> Unit = { tab ->
            backStack.clear()
            backStack.add(
                when (tab) {
                    NavigationTab.Rides -> Route.Rides
                    NavigationTab.Search -> Route.Search
                    NavigationTab.Account -> Route.Account
                }
            )
        }

        // Replaces the stack, so "back" does not return to login
        val showFirstTab: () -> Unit = {
            backStack.clear()
            backStack.add(Route.Search)
        }

        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
                entryProvider = entryProvider {
                    entry<Route.Login> {
                        LoginScreen(onLoggedIn = showFirstTab, onRegisterClick = { backStack.add(Route.Register) })
                    }
                    entry<Route.Register> {
                        RegisterScreen(onBack = { backStack.removeLastOrNull() }, onRegistered = showFirstTab)
                    }
                    entry<Route.Search> {
                        HomeScreen(onCarClick = { backStack.add(Route.CarDetail(it)) }, onTabClick = onTabClick)
                    }
                    entry<Route.CarDetail> {
                        // TODO backend: pass route.carId to CarDetailScreen so it loads that car instead of the sample car
                        CarDetailScreen(onBack = { backStack.removeLastOrNull() }, onTabClick = onTabClick)
                    }
                    entry<Route.Rides> {
                        PlaceholderScreen(tab = NavigationTab.Rides, onTabClick = onTabClick)
                    }
                    entry<Route.Account> {
                        PlaceholderScreen(
                            tab = NavigationTab.Account,
                            onTabClick = onTabClick,
                            onMyCarsClick = { backStack.add(Route.MyCars) }
                        )
                    }
                    entry<Route.MyCars> {
                        MyCarsScreen(
                            onBack = { backStack.removeLastOrNull() },
                            onAddCar = { backStack.add(Route.AddCar) },
                            onEditCar = { backStack.add(Route.EditCar(it)) },
                            onCostsClick = { backStack.add(Route.CarCost(it)) },
                            onTabClick = onTabClick
                        )
                    }
                    entry<Route.AddCar> {
                        CarFormScreen(
                            onBack = { backStack.removeLastOrNull() },
                            onCarCreated = {
                                backStack.removeLastOrNull()
                                backStack.add(Route.EditCar(it))
                            },
                            onTabClick = onTabClick
                        )
                    }
                    entry<Route.EditCar> { route ->
                        CarFormScreen(
                            carId = route.carId,
                            onBack = { backStack.removeLastOrNull() },
                            onSaved = { backStack.removeLastOrNull() },
                            onTabClick = onTabClick
                        )
                    }
                    entry<Route.CarCost> {
                        // TODO backend: pass route.carId to CarCostScreen so it loads that car instead of the sample car
                        CarCostScreen(onBack = { backStack.removeLastOrNull() }, onTabClick = onTabClick)
                    }
                },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            )
        }
    }
}
