package nl.carsharing.app.ui.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleRides
import nl.carsharing.app.ui.models.ActiveRideSummary
import nl.carsharing.app.ui.models.RideLocationIssue
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.viewmodels.ActiveRideUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertTrue

class ActiveRideScreenTest {

    private val riding = ActiveRideUiState.Success(
        rideId = 1,
        carId = 1,
        ride = SampleRides.details,
        stats = SampleRides.stats,
        summary = SampleRides.summary
    )
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun ComposeUiTest.setActiveRide(
        uiState: ActiveRideUiState,
        locationIssue: RideLocationIssue? = null,
        onAllowLocation: () -> Unit = { },
        onRoute: () -> Unit = { },
        onFinishClick: () -> Unit = { },
        onRetry: () -> Unit = { }
    ) {
        setContent {
            ActiveRideContent(
                uiState = uiState,
                locationIssue = locationIssue,
                onAllowLocation = onAllowLocation,
                onRoute = onRoute,
                onFinishClick = onFinishClick,
                onRetry = onRetry,
                onBack = { },
                onTabClick = { }
            )
        }
    }

    private fun ComposeUiTest.setFinishDialog(
        status: SubmitStatus,
        summary: ActiveRideSummary = SampleRides.summary,
        locationIssue: RideLocationIssue? = null,
        onAllowLocation: () -> Unit = { },
        onConfirm: () -> Unit = { },
        onCancel: () -> Unit = { }
    ) {
        setContent {
            FinishDialog(SampleRides.stats.distanceM, summary, locationIssue, onAllowLocation, status, onConfirm, onCancel)
        }
    }

    // ---------- Ride page ----------

    @Test
    fun `location turned off on the phone is explained without a permission button`() = runComposeUiTest {
        setActiveRide(riding, RideLocationIssue.DeviceOff)

        onNodeWithText(getString(Res.string.active_ride_location_disabled)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_location_allow)).assertDoesNotExist()
    }

    @Test
    fun `shows speed, distance, average speed and the car`() = runComposeUiTest {
        val separator = getString(Res.string.decimal_separator)
        val distance = formatDecimal(SampleRides.stats.distanceM / 1000.0, 1, separator)
        setActiveRide(riding)

        onNodeWithText(SampleRides.stats.speedKmh.toString()).assertIsDisplayed()
        onNodeWithText(getString(Res.string.distance_km, distance)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_speed_value, SampleRides.stats.avgSpeedKmh)).assertIsDisplayed()
        onNodeWithText(SampleRides.details.carName).performScrollTo().assertIsDisplayed()
        onNodeWithText(SampleRides.details.licensePlate).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `during a ride the screen should stay on message is shown`() = runComposeUiTest {
        setActiveRide(riding)

        onNodeWithText(getString(Res.string.active_ride_keep_open)).assertIsDisplayed()
    }

    @Test
    fun `while loading shows a loading indicator`() = runComposeUiTest {
        setActiveRide(ActiveRideUiState.Loading)

        onNode(progress).assertIsDisplayed()
    }

    @Test
    fun `loading error shows message and retry calls onRetry`() = runComposeUiTest {
        var retried = false
        setActiveRide(ActiveRideUiState.Error(Res.string.error_network), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `without active ride shows a message`() = runComposeUiTest {
        setActiveRide(ActiveRideUiState.NoActiveRide)

        onNodeWithText(getString(Res.string.active_ride_none)).assertIsDisplayed()
    }

    @Test
    fun `finish ride calls onFinishClick`() = runComposeUiTest {
        var finishClicked = false
        setActiveRide(riding, onFinishClick = { finishClicked = true })

        onNodeWithText(getString(Res.string.active_ride_finish)).performScrollTo().performClick()

        assertTrue(finishClicked)
    }

    @Test
    fun `route calls onRoute`() = runComposeUiTest {
        var routeClicked = false
        setActiveRide(riding, onRoute = { routeClicked = true })

        onNodeWithText(getString(Res.string.my_reservations_route)).performScrollTo().performClick()

        assertTrue(routeClicked)
    }

    @Test
    fun `loading route shows a loading indicator and disables the route button`() = runComposeUiTest {
        setActiveRide(riding.copy(routeStatus = SubmitStatus.Loading))

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_reservations_route)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `route error shows the message`() = runComposeUiTest {
        setActiveRide(riding.copy(routeStatus = SubmitStatus.Error(Res.string.route_error_no_location)))

        onNodeWithText(getString(Res.string.route_error_no_location)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.my_reservations_route)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `without location access shows an explanation with a button that calls onAllowLocation`() = runComposeUiTest {
        var allowClicked = false
        setActiveRide(riding, RideLocationIssue.NoAccess, onAllowLocation = { allowClicked = true })

        onNodeWithText(getString(Res.string.active_ride_location_allow)).performScrollTo().performClick()

        onNodeWithText(getString(Res.string.active_ride_location_off)).assertIsDisplayed()
        assertTrue(allowClicked)
    }

    @Test
    fun `with location access there is no location explanation`() = runComposeUiTest {
        setActiveRide(riding)

        onNodeWithText(getString(Res.string.active_ride_location_allow)).assertDoesNotExist()
    }

    // ---------- Finish dialog ----------

    @Test
    fun `finishing shows the measured distance and confirm calls onConfirm`() = runComposeUiTest {
        val distance = formatDecimal(
            SampleRides.stats.distanceM.toDouble(),
            0,
            getString(Res.string.decimal_separator),
            getString(Res.string.grouping_separator)
        )
        var confirmed = false
        setFinishDialog(SubmitStatus.Idle, onConfirm = { confirmed = true })

        onNodeWithText(getString(Res.string.active_ride_finish_confirm)).performScrollTo().performClick()

        onNodeWithText(getString(Res.string.active_ride_distance_m, distance)).assertIsDisplayed()
        assertTrue(confirmed)
    }

    @Test
    fun `cancel when finishing calls onCancel`() = runComposeUiTest {
        var cancelled = false
        setFinishDialog(SubmitStatus.Idle, onCancel = { cancelled = true })

        onNodeWithText(getString(Res.string.dialog_cancel)).performScrollTo().performClick()

        assertTrue(cancelled)
    }

    @Test
    fun `finishing in progress shows a loading indicator and disables the buttons`() = runComposeUiTest {
        setFinishDialog(SubmitStatus.Loading)

        onNode(progress).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.dialog_cancel)).assertIsNotEnabled()
        onNodeWithText(getString(Res.string.active_ride_finish_confirm)).assertIsNotEnabled()
    }

    @Test
    fun `finish error shows the message`() = runComposeUiTest {
        setFinishDialog(SubmitStatus.Error(Res.string.active_ride_error_finish))

        onNodeWithText(getString(Res.string.active_ride_error_finish)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_finish_confirm)).assertIsEnabled()
    }

    @Test
    fun `without GPS location finish is disabled with an explanation`() = runComposeUiTest {
        setFinishDialog(SubmitStatus.Idle, summary = SampleRides.summary.copy(latitude = null, longitude = null))

        onNodeWithText(getString(Res.string.active_ride_no_location)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_finish_confirm)).assertIsNotEnabled()
    }

    @Test
    fun `with only an estimated location finish asks for the precise location`() = runComposeUiTest {
        var allowClicked = false
        setFinishDialog(
            SubmitStatus.Idle,
            summary = SampleRides.summary.copy(latitude = null, longitude = null),
            locationIssue = RideLocationIssue.Approximate,
            onAllowLocation = { allowClicked = true }
        )

        onNodeWithText(getString(Res.string.active_ride_location_allow)).performScrollTo().performClick()

        onNodeWithText(getString(Res.string.active_ride_location_approximate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_finish_confirm)).assertIsNotEnabled()
        assertTrue(allowClicked)
    }

    @Test
    fun `finished ride shows the bonus points and close calls onClose`() = runComposeUiTest {
        var closed = false
        setContent {
            ResultDialog(SampleRides.result, onClose = { closed = true })
        }

        onNodeWithText(getString(Res.string.common_close)).performScrollTo().performClick()

        onNodeWithText(SampleRides.result.carName).assertIsDisplayed()
        onNodeWithText(getString(Res.string.active_ride_bonus_value, SampleRides.result.bonusPoints)).assertIsDisplayed()
        assertTrue(closed)
    }
}
