package nl.carsharing.app.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.resources.*
import nl.carsharing.app.sample.SampleReservations
import nl.carsharing.app.ui.util.DateTimeFormat
import nl.carsharing.app.ui.util.formatDecimal
import nl.carsharing.app.ui.viewmodels.ReservationUiState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReservationScreenTest {

    private val start = SampleReservations.confirmation.start
    private val end = SampleReservations.confirmation.end
    private val empty = ReservationUiState.Success(SampleReservations.car)
    private val filled = empty.copy(start = start, end = end)

    private fun ComposeUiTest.setReservation(
        uiState: ReservationUiState,
        onStartChange: (LocalDateTime) -> Unit = { },
        onConfirm: () -> Unit = { },
        onRetry: () -> Unit = { },
        onBack: () -> Unit = { }
    ) {
        setContent {
            ReservationContent(
                uiState = uiState,
                onStartChange = onStartChange,
                onEndChange = { },
                onConfirm = onConfirm,
                onRetry = onRetry,
                onBack = onBack,
                onTabClick = { },
                today = start.date
            )
        }
    }

    @Test
    fun `toont naam en kenteken van de auto`() = runComposeUiTest {
        setReservation(empty)

        onNodeWithText(SampleReservations.car.name).assertIsDisplayed()
        onNodeWithText(SampleReservations.car.licensePlate).assertIsDisplayed()
    }

    @Test
    fun `zonder periode staat de bevestigknop uit`() = runComposeUiTest {
        setReservation(empty)

        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `geldige periode toont de tijden en zet de bevestigknop aan`() = runComposeUiTest {
        setReservation(filled)

        onNodeWithText(DateTimeFormat.format(start)).assertIsDisplayed()
        onNodeWithText(DateTimeFormat.format(end)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.reservation_error_period)).assertDoesNotExist()
        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `eindtijd voor de starttijd toont een fout en zet de bevestigknop uit`() = runComposeUiTest {
        setReservation(empty.copy(start = end, end = start))

        onNodeWithText(getString(Res.string.reservation_error_period)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `geldige periode toont het aantal dagen en de totaalprijs`() = runComposeUiTest {
        // Two hours longer than a day, so two started days of 45 euro
        setReservation(filled.copy(end = LocalDateTime(end.date, LocalTime(end.hour + 2, 0))))
        val total = formatDecimal(90.0, 2, getString(Res.string.decimal_separator))

        onNodeWithText("2").performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.price_amount, total)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `zonder geldige periode staat er geen totaalprijs`() = runComposeUiTest {
        setReservation(empty.copy(start = end, end = start))

        onNodeWithText(getString(Res.string.reservation_total)).assertDoesNotExist()
    }

    @Test
    fun `precies 30 dagen mag`() = runComposeUiTest {
        setReservation(filled.copy(end = LocalDateTime(2026, 12, 20, 10, 0)))

        onNodeWithText(getString(Res.string.reservation_error_too_long, 30)).assertDoesNotExist()
        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsEnabled()
    }

    @Test
    fun `langer dan 30 dagen toont de grens en zet de bevestigknop uit`() = runComposeUiTest {
        setReservation(filled.copy(end = LocalDateTime(2026, 12, 20, 10, 1)))

        onNodeWithText(getString(Res.string.reservation_error_too_long, 30)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `bevestigen roept onConfirm aan`() = runComposeUiTest {
        var confirmed = false
        setReservation(filled, onConfirm = { confirmed = true })

        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().performClick()

        assertTrue(confirmed)
    }

    @Test
    fun `starttijd kiezen roept onStartChange aan met de gekozen datum en tijd`() = runComposeUiTest {
        var picked: LocalDateTime? = null
        setReservation(empty.copy(start = start), onStartChange = { picked = it })

        onAllNodesWithContentDescription(getString(Res.string.select_date_time))[0].performClick()
        onNodeWithText(getString(Res.string.dialog_ok)).performClick()
        onNodeWithText(getString(Res.string.dialog_ok)).performClick()

        assertEquals(start, picked)
    }

    @Test
    fun `de datumkiezer staat geen dagen voor vandaag toe`() = runComposeUiTest {
        setReservation(empty.copy(start = start))
        // Day cells are buttons with the full date as text, e.g. "Thursday, November 19, 2026" or "donderdag 19 november 2026"
        fun day(number: Int) = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and
            hasText(" $number", substring = true)

        onAllNodesWithContentDescription(getString(Res.string.select_date_time))[0].performClick()

        onAllNodes(day(start.day - 1)).assertCountEquals(1).assertAll(isNotEnabled())
        onAllNodes(day(start.day + 1)).assertCountEquals(1).assertAll(isEnabled())
    }

    @Test
    fun `bezig met reserveren toont een voortgangsindicator en zet de bevestigknop uit`() = runComposeUiTest {
        setReservation(filled.copy(status = SubmitStatus.Loading))

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).performScrollTo().assertIsDisplayed()
        onNodeWithText(getString(Res.string.reservation_confirm)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `overlappende reservering toont de melding`() = runComposeUiTest {
        setReservation(filled.copy(status = SubmitStatus.Error(Res.string.reservation_error_overlap)))

        onNodeWithText(getString(Res.string.reservation_error_overlap)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `laden toont een voortgangsindicator en geen bevestigknop`() = runComposeUiTest {
        setReservation(ReservationUiState.Loading)

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        onNodeWithText(getString(Res.string.reservation_confirm)).assertDoesNotExist()
    }

    @Test
    fun `fout toont de melding en opnieuw proberen roept onRetry aan`() = runComposeUiTest {
        var retried = false
        setReservation(ReservationUiState.Error(Res.string.error_network), onRetry = { retried = true })

        onNodeWithText(getString(Res.string.load_retry)).performClick()

        onNodeWithText(getString(Res.string.error_network)).assertIsDisplayed()
        assertTrue(retried)
    }

    @Test
    fun `terugknop roept onBack aan`() = runComposeUiTest {
        var backClicked = false
        setReservation(ReservationUiState.Loading, onBack = { backClicked = true })

        onNodeWithContentDescription(getString(Res.string.detail_back)).performClick()

        assertTrue(backClicked)
    }

    @Test
    fun `tijdens versturen doen de terugpijl, de onderbalk en systeem-terug niets, daarna weer wel`() = runComposeUiTest {
        var status by mutableStateOf<SubmitStatus>(SubmitStatus.Loading)
        var backs = 0
        var tabClicks = 0
        var systemBacks = 0
        // Stands in for NavDisplay: the fallback only runs when the screen does not swallow the back
        val dispatcher = NavigationEventDispatcher(onBackCompletedFallback = { systemBacks++ })
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = dispatcher
        }
        val input = DirectNavigationEventInput()
        dispatcher.addInput(input)
        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                ReservationContent(
                    uiState = filled.copy(status = status),
                    onStartChange = { },
                    onEndChange = { },
                    onConfirm = { },
                    onRetry = { },
                    onBack = { backs++ },
                    onTabClick = { tabClicks++ },
                    today = start.date
                )
            }
        }
        val back = getString(Res.string.detail_back)
        val ridesTab = getString(Res.string.tab_rides)

        onNodeWithContentDescription(back).performClick()
        onNodeWithText(ridesTab).performClick()
        runOnIdle { input.backCompleted() }
        runOnIdle {
            assertEquals(0, backs)
            assertEquals(0, tabClicks)
            assertEquals(0, systemBacks)
            status = SubmitStatus.Idle
        }
        onNodeWithContentDescription(back).performClick()
        onNodeWithText(ridesTab).performClick()
        runOnIdle { input.backCompleted() }

        runOnIdle {
            assertEquals(1, backs)
            assertEquals(1, tabClicks)
            assertEquals(1, systemBacks)
        }
    }
}
