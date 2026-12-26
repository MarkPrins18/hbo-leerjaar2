package nl.carsharing.app.ui.screens

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleReservations
import nl.carsharing.app.ui.viewmodels.MyReservationsUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MyReservationsScreenTest {

    // The first sample reservation is running at this moment, the second one is still to come.
    private val now = LocalDateTime(2026, 11, 20, 12, 0).toInstant(TimeZone.currentSystemDefault())
    private val running = SampleReservations.mine[0]
    private val upcoming = SampleReservations.mine[1]
    private val withRide = MyReservationsUiState.Success(SampleReservations.activeRide, SampleReservations.mine)
    private val withoutRide = withRide.copy(activeRide = null)

    private fun ComposeUiTest.setMyReservations(
        uiState: MyReservationsUiState,
        onViewRide: (Int) -> Unit = { },
        onRoute: (Int) -> Unit = { },
        onStartRide: (Int) -> Unit = { },
        onCancel: (Int) -> Unit = { },
        onRetry: () -> Unit = { }
    ) {
        setContent {
            MyReservationsContent(
                uiState = uiState,
                now = now,
                onViewRide = onViewRide,
                onRoute = onRoute,
                onStartRide = onStartRide,
                onCancel = onCancel,
                onRetry = onRetry,
                onTabClick = { }
            )
        }
    }

    @Test
    fun `shows the ongoing ride and the count of reservations`() = runComposeUiTest {
        setMyReservations(withRide)

        // SectionHeader shows its text in capitals.
        onNodeWithText(getString(Res.string.my_reservations_active_ride), ignoreCase = true).assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_reservations_list, SampleReservations.mine.size), ignoreCase = true)
            .assertIsDisplayed()
        onNodeWithText(upcoming.carName).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `viewing the ongoing ride calls onViewRide with the id of the ride`() = runComposeUiTest {
        var viewedId: Int? = null
        setMyReservations(withRide, onViewRide = { viewedId = it })

        onNodeWithText(getString(Res.string.my_reservations_view)).performClick()

        assertEquals(SampleReservations.activeRide.id, viewedId)
    }

    @Test
    fun `during an ongoing ride there is no start ride button`() = runComposeUiTest {
        setMyReservations(withRide)

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).assertDoesNotExist()
    }

    @Test
    fun `start ride calls onStartRide with the id of the ongoing reservation`() = runComposeUiTest {
        var startedId: Int? = null
        setMyReservations(withoutRide, onStartRide = { startedId = it })

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).performScrollTo().performClick()

        assertEquals(running.id, startedId)
    }

    @Test
    fun `cancel calls onCancel with the id of the upcoming reservation`() = runComposeUiTest {
        var cancelledId: Int? = null
        setMyReservations(withoutRide, onCancel = { cancelledId = it })

        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().performClick()

        assertEquals(upcoming.id, cancelledId)
    }

    @Test
    fun `cancel dialog only cancels after confirming`() = runComposeUiTest {
        var confirmed = false
        var dismissed = false
        setContent {
            CancelReservationDialog(upcoming, onConfirm = { confirmed = true }, onDismiss = { dismissed = true })
        }

        onNodeWithText(upcoming.carName, substring = true).assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_reservations_cancel_keep)).performClick()
        assertTrue(dismissed)
        assertFalse(confirmed)

        onNodeWithText(getString(Res.string.my_reservations_cancel_confirm)).performClick()
        assertTrue(confirmed)
    }

    @Test
    fun `route calls onRoute with the id of the car`() = runComposeUiTest {
        var routedCarId: Int? = null
        setMyReservations(withoutRide, onRoute = { routedCarId = it })

        onAllNodesWithText(getString(Res.string.my_reservations_route))[1].performScrollTo().performClick()

        assertEquals(upcoming.carId, routedCarId)
    }

    @Test
    fun `while fetching the route the buttons are disabled`() = runComposeUiTest {
        setMyReservations(withoutRide.copy(routeStatus = SubmitStatus.Loading))

        onAllNodesWithText(getString(Res.string.my_reservations_route))[1].performScrollTo().assertIsNotEnabled()
        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `during an action the buttons are disabled`() = runComposeUiTest {
        setMyReservations(withoutRide.copy(busyReservationId = upcoming.id))

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).performScrollTo().assertIsNotEnabled()
        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `empty list shows no reservations yet`() = runComposeUiTest {
        setMyReservations(MyReservationsUiState.Empty)

        onNodeWithText(getString(Res.string.my_reservations_empty)).assertIsDisplayed()
    }

    @Test
    fun `loading shows a progress indicator`() = runComposeUiTest {
        setMyReservations(MyReservationsUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun `error shows the message and retry calls onRetry`() = runComposeUiTest {
        var retried = false
        setMyReservations(MyReservationsUiState.Error(Res.string.error_network), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }
}
