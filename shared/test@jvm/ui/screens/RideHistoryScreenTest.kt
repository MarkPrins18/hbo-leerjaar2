package nl.carsharing.app.ui.screens

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleRides
import nl.carsharing.app.ui.viewmodels.RideHistoryUiState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RideHistoryScreenTest {

    private fun ComposeUiTest.setRideHistory(
        uiState: RideHistoryUiState,
        onRideClick: (Int) -> Unit = { },
        onRetry: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            RideHistoryContent(
                uiState = uiState,
                onRideClick = onRideClick,
                onRetry = onRetry,
                onBack = onBack,
                onTabClick = { }
            )
        }
    }

    @Test
    fun `shows the count of rides and the car of each ride`() = runComposeUiTest {
        setRideHistory(RideHistoryUiState.Success(SampleRides.history))

        onNodeWithText(getString(Res.string.ride_history_stat_total_distance)).assertIsDisplayed()
        onNodeWithText(SampleRides.history.size.toString()).assertIsDisplayed()
        SampleRides.history.forEach { ride ->
            onNodeWithText(ride.carName).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `click on a ride calls onRideClick with the id of that ride`() = runComposeUiTest {
        var clickedId: Int? = null
        val ride = SampleRides.history[1]
        setRideHistory(RideHistoryUiState.Success(SampleRides.history), onRideClick = { clickedId = it })

        onNodeWithText(ride.carName).performScrollTo().performClick()

        assertEquals(ride.id, clickedId)
    }

    @Test
    fun `empty history shows no rides yet`() = runComposeUiTest {
        setRideHistory(RideHistoryUiState.Empty)

        onNodeWithText(getString(Res.string.ride_history_empty)).assertIsDisplayed()
    }

    @Test
    fun `loading shows a progress indicator`() = runComposeUiTest {
        setRideHistory(RideHistoryUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun `error shows the message and retry calls onRetry`() = runComposeUiTest {
        var retried = false
        setRideHistory(RideHistoryUiState.Error(Res.string.error_network), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `back button calls onBack`() = runComposeUiTest {
        var backClicked = false
        setRideHistory(RideHistoryUiState.Loading, onBack = { backClicked = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }
}
