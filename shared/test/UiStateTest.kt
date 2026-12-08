import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.ui.models.ReservationCar
import nl.carsharing.app.ui.models.RideHistoryItem
import nl.carsharing.app.ui.viewmodels.ReservationUiState
import nl.carsharing.app.ui.viewmodels.RideHistoryUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

// ==================== Test data ====================

private val Morning = LocalDateTime(2027, 1, 10, 10, 0)
private val Evening = LocalDateTime(2027, 1, 10, 18, 0)
private val car = ReservationCar("Toyota Yaris", "AB-123-C", 45.0)

private fun historyItem(id: Int, distanceM: Int) = RideHistoryItem(
    id, "Toyota Yaris", "AB-123-C", Morning, Evening, 30.minutes, distanceM, 1.0, 1.0, 5
)

// ==================== 1. UiState: ReservationUiState.Success ====================

class ReservationUiStateTest {

    @Test
    fun `zonder periode is bevestigen niet mogelijk`() {
        val state = ReservationUiState.Success(car)

        assertFalse(state.canConfirm)
        assertFalse(state.periodInvalid)
    }

    @Test
    fun `eindtijd na starttijd kan bevestigd worden`() {
        val state = ReservationUiState.Success(car, start = Morning, end = Evening)

        assertTrue(state.canConfirm)
        assertFalse(state.periodInvalid)
    }

    @Test
    fun `eindtijd gelijk aan starttijd is een ongeldige periode`() {
        val state = ReservationUiState.Success(car, start = Morning, end = Morning)

        assertTrue(state.periodInvalid)
        assertFalse(state.canConfirm)
    }

    @Test
    fun `eindtijd voor starttijd is een ongeldige periode`() {
        val state = ReservationUiState.Success(car, start = Evening, end = Morning)

        assertTrue(state.periodInvalid)
        assertFalse(state.canConfirm)
    }

    @Test
    fun `tijdens het versturen kan niet nogmaals bevestigd worden`() {
        val state = ReservationUiState.Success(car, start = Morning, end = Evening, submitting = true)

        assertFalse(state.canConfirm)
    }
}

// ==================== 2. UiState: RideHistoryUiState.Success ====================

class RideHistoryUiStateTest {

    @Test
    fun `totale afstand is de som van alle ritten`() {
        val state = RideHistoryUiState.Success(listOf(historyItem(1, 31_400), historyItem(2, 88_000)))

        assertEquals(119_400, state.totalDistanceM)
    }

    @Test
    fun `een lijst zonder ritten heeft afstand nul`() {
        assertEquals(0, RideHistoryUiState.Success(emptyList()).totalDistanceM)
    }
}
