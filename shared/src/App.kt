package nl.carsharing.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.room3.RoomDatabase
import nl.carsharing.app.api.Session
import nl.carsharing.app.data.AppLanguage
import nl.carsharing.app.data.AppSettingsRepository
import nl.carsharing.app.data.ThemeMode
import nl.carsharing.app.db.AppDatabase
import nl.carsharing.app.dependencies.appModules
import nl.carsharing.app.dependencies.databaseModule
import nl.carsharing.app.navigation.Route
import nl.carsharing.app.navigation.carSharingSavedStateConfig
import nl.carsharing.app.ui.components.NavigationTab
import nl.carsharing.app.ui.screens.*
import nl.carsharing.app.ui.theme.CarSharingTheme
import nl.carsharing.app.ui.util.PlatformSettings
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.dsl.koinConfiguration

@Composable
fun App(platform: PlatformSettings, databaseBuilder: RoomDatabase.Builder<AppDatabase>) {
    KoinApplication(configuration = koinConfiguration { modules(appModules + databaseModule(databaseBuilder)) }) {
        AppContent(platform)
    }
}

@Composable
private fun AppContent(platform: PlatformSettings) {
    val settings = koinInject<AppSettingsRepository>()
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val language by settings.language.collectAsStateWithLifecycle()
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    platform.SystemBarsEffect(themeMode, darkTheme)

    platform.ProvideLanguage(language?.code) {
        CarSharingTheme(darkTheme = darkTheme) {
            AppNavigation(settings, platform)
        }
    }
}

@Composable
private fun AppNavigation(settings: AppSettingsRepository, platform: PlatformSettings) {
    val session = koinInject<Session>()
    // Session is the only source of truth: after process death it reads the stored token, so the saved stacks stay usable
    val token by session.token.collectAsStateWithLifecycle()
    val loggedIn = token != null
    val isLoggedIn = { session.token.value != null }
    var currentTab by rememberSaveable { mutableStateOf(NavigationTab.Search) }
    val tabStacks = mapOf(
        NavigationTab.Search to rememberNavBackStack(carSharingSavedStateConfig, NavigationTab.Search.root),
        NavigationTab.Rides to rememberNavBackStack(carSharingSavedStateConfig, NavigationTab.Rides.root),
        NavigationTab.Account to rememberNavBackStack(carSharingSavedStateConfig, NavigationTab.Account.root),
    )
    // Entry lambdas can outlive a recomposition, so they look up the active stack via this
    val currentStack = { tabStacks.getValue(currentTab) }

    val navigate: (Route) -> Unit = { route ->
        val stack = currentStack()
        if (stack.lastOrNull() != route) stack.add(route)
    }
    val navigateLoggedIn: (Route) -> Unit = { route ->
        navigate(if (isLoggedIn()) route else Route.Login(redirect = route))
    }
    // Emptied, not reset to their root: only a root that leaves the stack counts as popped,
    // so the decorators clear its saved state and ViewModels and the next user gets a fresh screen
    val clearLoggedInStacks: () -> Unit = {
        tabStacks.getValue(NavigationTab.Rides).clear()
        tabStacks.getValue(NavigationTab.Account).clear()
        currentTab = NavigationTab.Search
    }
    val clearLoggedInScreens: () -> Unit = {
        tabStacks.getValue(NavigationTab.Search).removeAll { it is Route.Reservation }
        clearLoggedInStacks()
    }
    val goBack: () -> Unit = {
        val stack = currentStack()
        val leavingLogin = stack.lastOrNull() is Route.Login
        if (stack.size > 1) stack.removeLastOrNull()
        else if (currentTab != NavigationTab.Search) currentTab = NavigationTab.Search
        // Not logged in again after the session expired: a logout after all
        if (leavingLogin && session.expiredUserId != null) {
            session.clear()
            clearLoggedInScreens()
        }
    }
    // Rides and Account are empty while logged out (see clearLoggedInStacks), so their root is added when shown
    val showTab: (NavigationTab) -> Unit = { tab ->
        val stack = tabStacks.getValue(tab)
        if (stack.isEmpty()) stack.add(tab.root)
        currentTab = tab
    }
    // Also for cross-tab navigation, e.g. from the Search stack to the Rides root
    val showTabRoot: (NavigationTab) -> Unit = { tab ->
        val stack = tabStacks.getValue(tab)
        while (stack.size > 1) stack.removeLastOrNull()
        showTab(tab)
    }
    val onTabClick: (NavigationTab) -> Unit = { tab ->
        when {
            tab == currentTab -> showTabRoot(tab)
            tab != NavigationTab.Search && !isLoggedIn() -> navigate(Route.Login(redirect = tab.root))
            else -> showTab(tab)
        }
    }
    // Login/Register are popped, so back does not return to them and their state (with the password) is cleared
    val onLoggedIn: () -> Unit = {
        val stack = currentStack()
        val redirect = stack.filterIsInstance<Route.Login>().last().redirect
        stack.removeAll { it is Route.Login || it is Route.Register }
        val tab = NavigationTab.entries.firstOrNull { it.root == redirect }
        val expiredUserId = session.expiredUserId
        when {
            // The screens still hold the data and input of the previous user
            expiredUserId != null && expiredUserId != session.userId -> clearLoggedInScreens()
            tab != null -> showTabRoot(tab)
            else -> navigate(redirect)
        }
    }
    val logout: () -> Unit = {
        session.clear()
        val searchStack = tabStacks.getValue(NavigationTab.Search)
        while (searchStack.size > 1) searchStack.removeLastOrNull()
        clearLoggedInStacks()
    }

    // Expired session: login on top of the current screen, which keeps its input for the same user.
    // Otherwise restored stacks may hold screens that need login (no stored token): back to public Search
    LaunchedEffect(loggedIn) {
        if (loggedIn) return@LaunchedEffect
        val stack = currentStack()
        when {
            session.expiredUserId == null -> clearLoggedInScreens()
            stack.none { it is Route.Login } -> stack.add(Route.Login(redirect = stack.last() as Route, expired = true))
        }
    }

    val entryProvider = entryProvider<NavKey> {
        entry<Route.Login> { route ->
            LoginScreen(
                sessionExpired = route.expired,
                onLoggedIn = onLoggedIn,
                onRegisterClick = { navigate(Route.Register) },
                onBack = goBack
            )
        }
        entry<Route.Register> {
            RegisterScreen(onBack = goBack, onRegistered = onLoggedIn)
        }
        entry<Route.Search> {
            HomeScreen(onCarClick = { navigate(Route.CarDetail(it)) }, onTabClick = onTabClick)
        }
        entry<Route.CarDetail> { route ->
            CarDetailScreen(
                carId = route.carId,
                onBack = goBack,
                onRentClick = { navigateLoggedIn(Route.Reservation(it)) },
                onTabClick = onTabClick
            )
        }
        entry<Route.Reservation> { route ->
            ReservationScreen(
                carId = route.carId,
                onBack = goBack,
                onGoToReservations = {
                    goBack()
                    showTabRoot(NavigationTab.Rides)
                },
                onTabClick = onTabClick
            )
        }
        entry<Route.Rides> {
            MyReservationsScreen(
                onViewRide = { navigate(Route.ActiveRide) },
                onRideStarted = { navigate(Route.ActiveRide) },
                onTabClick = onTabClick
            )
        }
        entry<Route.ActiveRide> {
            ActiveRideScreen(
                onBack = goBack,
                onFinished = { showTabRoot(NavigationTab.Rides) },
                onTabClick = onTabClick
            )
        }
        entry<Route.Account> {
            // Read here and not passed into AppNavigation: entry lambdas can outlive a recomposition
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            val language by settings.language.collectAsStateWithLifecycle()
            AccountScreen(
                themeMode = themeMode,
                language = language ?: AppLanguage.fromLanguageTag(LocalLocale.current.language),
                onThemeModeChange = settings::setThemeMode,
                onLanguageChange = settings::setLanguage,
                onMyCarsClick = { navigate(Route.MyCars) },
                onRideHistoryClick = { navigate(Route.RideHistory) },
                onLogout = logout,
                onTabClick = onTabClick
            )
        }
        entry<Route.RideHistory> {
            RideHistoryScreen(onBack = goBack, onTabClick = onTabClick)
        }
        entry<Route.MyCars> {
            MyCarsScreen(
                onBack = goBack,
                onAddCar = { navigate(Route.AddCar) },
                onEditCar = { navigate(Route.EditCar(it)) },
                onRentalTermsClick = { navigate(Route.RentalTerms(it)) },
                onCostsClick = { navigate(Route.CarCost(it)) },
                onTabClick = onTabClick
            )
        }
        entry<Route.AddCar> {
            AddCarScreen(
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
            EditCarScreen(
                carId = route.carId,
                platform = platform,
                onBack = goBack,
                onSaved = goBack,
                onTabClick = onTabClick
            )
        }
        entry<Route.CarCost> { route ->
            CarCostScreen(carId = route.carId, onBack = goBack, onTabClick = onTabClick)
        }
        entry<Route.RentalTerms> { route ->
            RentalTermsScreen(carId = route.carId, onBack = goBack, onSaved = goBack, onTabClick = onTabClick)
        }
    }

    // Every stack is decorated, also when not shown, so its entries are not treated as popped
    // and keep their saved state and ViewModels (android/nav3-recipes multiplestacks)
    val tabEntries = mapOf(
        NavigationTab.Search to rememberStackEntries(tabStacks.getValue(NavigationTab.Search), entryProvider),
        NavigationTab.Rides to rememberStackEntries(tabStacks.getValue(NavigationTab.Rides), entryProvider),
        NavigationTab.Account to rememberStackEntries(tabStacks.getValue(NavigationTab.Account), entryProvider),
    )
    val expiredLoginIndex = currentStack().indexOfFirst { it is Route.Login && it.expired }
    // Search stays below the other tabs, so back on their root goes to Search
    val entries = when {
        // The screens of the expired session stay in their stack, but the back gesture must not preview them
        expiredLoginIndex > 0 ->
            tabEntries.getValue(NavigationTab.Search).take(1) + tabEntries.getValue(currentTab).drop(expiredLoginIndex)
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

private val NavigationTab.root: Route
    get() = when (this) {
        NavigationTab.Search -> Route.Search
        NavigationTab.Rides -> Route.Rides
        NavigationTab.Account -> Route.Account
    }
