package nl.carsharing.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleCars
import nl.carsharing.app.sample.SampleSearch
import nl.carsharing.app.ui.models.SearchFilters
import nl.carsharing.app.ui.viewmodels.HomeUiState
import nl.carsharing.app.ui.viewmodels.LoadState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeScreenTest {

    private fun ComposeUiTest.setHome(
        uiState: HomeUiState,
        onQueryChange: (String) -> Unit = { },
        filtersExpanded: Boolean = false,
        onToggleFilters: () -> Unit = { },
        onToggleMap: () -> Unit = { },
        onSearch: () -> Unit = { },
        onRestoreLastSearch: () -> Unit = { },
        onRetry: () -> Unit = { },
        onCarClick: (Int) -> Unit = { }
    ) {
        setContent {
            HomeContent(
                uiState = uiState,
                onQueryChange = onQueryChange,
                filtersExpanded = filtersExpanded,
                onToggleFilters = onToggleFilters,
                showMap = false,
                onToggleMap = onToggleMap,
                userPosition = null,
                locationUnavailable = false,
                onMyLocationClick = { },
                onFiltersChange = { },
                onSearch = onSearch,
                onRestoreLastSearch = onRestoreLastSearch,
                onRetry = onRetry,
                onCarClick = onCarClick,
                onTabClick = { }
            )
        }
    }

    // The bottom navigation has a tab with the same text as the search button.
    private fun ComposeUiTest.searchButton(text: String) =
        onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    @Test
    fun `toont het aantal en de namen van de beschikbare auto's`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Success(SampleCars.all)))

        // SectionHeader shows its text in capitals.
        onNodeWithText(getString(Res.string.home_available_cars, SampleCars.all.size), ignoreCase = true).assertIsDisplayed()
        SampleCars.all.forEach { car ->
            onNodeWithText(car.name).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `klik op een auto roept onCarClick aan met het id van die auto`() = runComposeUiTest {
        var clickedId: Int? = null
        setHome(HomeUiState(cars = LoadState.Success(SampleCars.all)), onCarClick = { clickedId = it })

        onNodeWithText(SampleCars.tesla.name).performScrollTo().performClick()

        assertEquals(SampleCars.tesla.id, clickedId)
    }

    @Test
    fun `lege lijst toont geen auto's gevonden`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Empty))

        onNodeWithText(getString(Res.string.home_no_cars)).assertIsDisplayed()
    }

    @Test
    fun `laden toont een voortgangsindicator`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Loading))

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun `fout toont de melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setHome(HomeUiState(cars = LoadState.Error(Res.string.error_network)), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `typen in het zoekveld roept onQueryChange aan`() = runComposeUiTest {
        var query by mutableStateOf("")
        setContent {
            HomeContent(
                uiState = HomeUiState(query = query, cars = LoadState.Empty),
                onQueryChange = { query = it },
                filtersExpanded = false,
                onToggleFilters = { },
                showMap = false,
                onToggleMap = { },
                userPosition = null,
                locationUnavailable = false,
                onMyLocationClick = { },
                onFiltersChange = { },
                onSearch = { },
                onRestoreLastSearch = { },
                onRetry = { },
                onCarClick = { },
                onTabClick = { }
            )
        }

        onNode(hasSetTextAction()).performTextInput("Tesla")

        assertEquals("Tesla", query)
        onNodeWithText("Tesla").assertIsDisplayed()
    }

    @Test
    fun `filterknop klapt de filters uit en zoeken roept onSearch aan`() = runComposeUiTest {
        var filtersExpanded by mutableStateOf(false)
        var searched = false
        setContent {
            HomeContent(
                uiState = HomeUiState(cars = LoadState.Empty),
                onQueryChange = { },
                filtersExpanded = filtersExpanded,
                onToggleFilters = { filtersExpanded = !filtersExpanded },
                showMap = false,
                onToggleMap = { },
                userPosition = null,
                locationUnavailable = false,
                onMyLocationClick = { },
                onFiltersChange = { },
                onSearch = { searched = true },
                onRestoreLastSearch = { },
                onRetry = { },
                onCarClick = { },
                onTabClick = { }
            )
        }
        val maxPrice = getString(Res.string.home_max_price)
        onNodeWithText(maxPrice).assertDoesNotExist()

        onNodeWithContentDescription(getString(Res.string.home_filters_toggle)).performClick()
        searchButton(getString(Res.string.home_search)).assertIsEnabled().performClick()

        assertTrue(filtersExpanded)
        onNodeWithText(maxPrice).assertIsDisplayed()
        assertTrue(searched)
    }

    @Test
    fun `negatieve maximumprijs schakelt de zoekknop uit`() = runComposeUiTest {
        setHome(
            HomeUiState(filters = SearchFilters(maxPrice = "-5"), cars = LoadState.Empty),
            filtersExpanded = true
        )

        searchButton(getString(Res.string.home_search)).assertIsNotEnabled()
    }

    @Test
    fun `laatste zoekopdracht herstellen roept onRestoreLastSearch aan`() = runComposeUiTest {
        var restored = false
        setHome(
            HomeUiState(lastSearch = SampleSearch.lastSearch, cars = LoadState.Empty),
            onRestoreLastSearch = { restored = true }
        )

        onNodeWithText(getString(Res.string.home_last_search)).performClick()

        assertTrue(restored)
    }

    @Test
    fun `zonder laatste zoekopdracht staat er geen herstelknop`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Empty))

        onNodeWithText(getString(Res.string.home_last_search)).assertDoesNotExist()
    }

    @Test
    fun `zonder GPS-positie staat boven de lijst dat afstanden vanaf Breda zijn`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Success(SampleCars.all)))

        onNodeWithText(getString(Res.string.home_distances_from_fallback)).assertIsDisplayed()
    }

    @Test
    fun `met GPS-positie staat de tekst over Breda er niet`() = runComposeUiTest {
        setHome(HomeUiState(cars = LoadState.Success(SampleCars.all), distancesFromFallback = false))

        onNodeWithText(getString(Res.string.home_distances_from_fallback)).assertDoesNotExist()
    }

    @Test
    fun `kaartknop toont Kaart en roept onToggleMap aan`() = runComposeUiTest {
        var mapToggled = false
        setHome(HomeUiState(cars = LoadState.Empty), onToggleMap = { mapToggled = true })

        onNodeWithText(getString(Res.string.home_show_map)).performClick()

        onNodeWithText(getString(Res.string.home_show_list)).assertDoesNotExist()
        assertTrue(mapToggled)
    }
}
