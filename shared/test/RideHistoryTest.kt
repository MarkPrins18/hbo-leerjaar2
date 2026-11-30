import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.ui.screens.RideHistoryItem
import nl.carsharing.app.ui.screens.RideHistoryUiState
import nl.carsharing.app.ui.screens.RideHistoryViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// ==================== Test data ====================

private fun testRide(
    id: Int = 1,
    start: LocalDateTime = LocalDateTime(2026, 11, 18, 9, 10),
    end: LocalDateTime = LocalDateTime(2026, 11, 18, 10, 2),
    distanceM: Int = 31_400
) = RideHistoryItem(
    id = id,
    carName = "Toyota Yaris",
    licensePlate = "AB-123-C",
    start = start,
    end = end,
    distanceM = distanceM,
    avgAcceleration = 1.2,
    avgDeceleration = 1.6,
    bonusPoints = 9
)

// ==================== 1. Pure functions: RideHistoryItem ====================

class RideHistoryItemTest {

    @Test
    fun `duur is het verschil tussen start en einde`() {
        assertEquals(52, testRide().duration.inWholeMinutes)
    }

    @Test
    fun `gemiddelde snelheid wordt berekend uit afstand en duur`() {
        assertEquals(36, testRide().avgSpeedKmh)
    }

    @Test
    fun `duur van nul geeft snelheid nul`() {
        val time = LocalDateTime(2026, 11, 18, 9, 10)

        assertEquals(0, testRide(start = time, end = time).avgSpeedKmh)
    }

    @Test
    fun `einde voor start geeft snelheid nul`() {
        val ride = testRide(start = LocalDateTime(2026, 11, 18, 10, 2), end = LocalDateTime(2026, 11, 18, 9, 10))

        assertEquals(0, ride.avgSpeedKmh)
    }
}

// ==================== 2. State: RideHistoryUiState ====================

class RideHistoryUiStateTest {

    @Test
    fun `totale afstand telt de afstanden van alle ritten op`() {
        val state = RideHistoryUiState(listOf(testRide(id = 1, distanceM = 31_400), testRide(id = 2, distanceM = 12_700)))

        assertEquals(44_100, state.totalDistanceM)
    }

    @Test
    fun `totale afstand van een lege lijst is nul`() {
        assertEquals(0, RideHistoryUiState().totalDistanceM)
    }

    @Test
    fun `geselecteerde rit komt uit de lijst`() {
        val state = RideHistoryUiState(listOf(testRide(id = 1), testRide(id = 2)), selectedRideId = 2)

        assertEquals(2, state.selectedRide?.id)
    }

    @Test
    fun `onbekend id geeft geen geselecteerde rit`() {
        val state = RideHistoryUiState(listOf(testRide(id = 1)), selectedRideId = 99)

        assertNull(state.selectedRide)
    }
}

// ==================== 3. ViewModel: RideHistoryViewModel ====================

class RideHistoryViewModelTest {

    @Test
    fun `tik op een rit selecteert die rit`() {
        val viewModel = RideHistoryViewModel()
        val id = viewModel.state.value.rides.first().id

        viewModel.onRideClick(id)

        assertEquals(id, viewModel.state.value.selectedRide?.id)
    }

    @Test
    fun `details sluiten wist de selectie`() {
        val viewModel = RideHistoryViewModel()
        viewModel.onRideClick(viewModel.state.value.rides.first().id)

        viewModel.dismissDetails()

        assertNull(viewModel.state.value.selectedRide)
    }
}
