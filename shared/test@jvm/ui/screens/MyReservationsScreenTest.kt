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
    fun `toont de lopende rit en het aantal reserveringen`() = runComposeUiTest {
        setMyReservations(withRide)

        // SectionHeader shows its text in capitals.
        onNodeWithText(getString(Res.string.my_reservations_active_ride), ignoreCase = true).assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_reservations_list, SampleReservations.mine.size), ignoreCase = true)
            .assertIsDisplayed()
        onNodeWithText(upcoming.carName).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bekijken van de lopende rit roept onViewRide aan met het id van de rit`() = runComposeUiTest {
        var viewedId: Int? = null
        setMyReservations(withRide, onViewRide = { viewedId = it })

        onNodeWithText(getString(Res.string.my_reservations_view)).performClick()

        assertEquals(SampleReservations.activeRide.id, viewedId)
    }

    @Test
    fun `tijdens een lopende rit is er geen knop start rit`() = runComposeUiTest {
        setMyReservations(withRide)

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).assertDoesNotExist()
    }

    @Test
    fun `start rit roept onStartRide aan met het id van de lopende reservering`() = runComposeUiTest {
        var startedId: Int? = null
        setMyReservations(withoutRide, onStartRide = { startedId = it })

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).performScrollTo().performClick()

        assertEquals(running.id, startedId)
    }

    @Test
    fun `annuleren roept onCancel aan met het id van de komende reservering`() = runComposeUiTest {
        var cancelledId: Int? = null
        setMyReservations(withoutRide, onCancel = { cancelledId = it })

        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().performClick()

        assertEquals(upcoming.id, cancelledId)
    }

    @Test
    fun `annuleringsdialoog annuleert pas na bevestigen`() = runComposeUiTest {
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
    fun `route roept onRoute aan met het id van de auto`() = runComposeUiTest {
        var routedCarId: Int? = null
        setMyReservations(withoutRide, onRoute = { routedCarId = it })

        onAllNodesWithText(getString(Res.string.my_reservations_route))[1].performScrollTo().performClick()

        assertEquals(upcoming.carId, routedCarId)
    }

    @Test
    fun `tijdens het ophalen van de route staan de knoppen uit`() = runComposeUiTest {
        setMyReservations(withoutRide.copy(routeStatus = SubmitStatus.Loading))

        onAllNodesWithText(getString(Res.string.my_reservations_route))[1].performScrollTo().assertIsNotEnabled()
        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `tijdens een actie staan de knoppen uit`() = runComposeUiTest {
        setMyReservations(withoutRide.copy(busyReservationId = upcoming.id))

        onNodeWithText(getString(Res.string.my_reservations_start_ride)).performScrollTo().assertIsNotEnabled()
        onNodeWithText(getString(Res.string.my_reservations_cancel)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `lege lijst toont nog geen reserveringen`() = runComposeUiTest {
        setMyReservations(MyReservationsUiState.Empty)

        onNodeWithText(getString(Res.string.my_reservations_empty)).assertIsDisplayed()
    }

    @Test
    fun `laden toont een voortgangsindicator`() = runComposeUiTest {
        setMyReservations(MyReservationsUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun `fout toont de melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setMyReservations(MyReservationsUiState.Error(Res.string.error_network), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }
}
