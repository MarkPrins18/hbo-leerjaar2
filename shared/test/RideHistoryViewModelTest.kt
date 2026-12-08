import contracts.models.RideStatus
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.viewmodels.RideHistoryUiState
import nl.carsharing.app.ui.viewmodels.RideHistoryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// ==================== 1. ViewModel: RideHistoryViewModel (S09) ====================

@OptIn(ExperimentalCoroutinesApi::class)
class RideHistoryViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun completed(id: Int, reservationId: Int, start: kotlin.time.Instant, distanceM: Double) = testRide(
        id = id, reservationId = reservationId, start = start, end = start + 30.minutes,
        status = RideStatus.COMPLETED, distanceM = distanceM, bonusPoints = 5
    )

    private fun server(rides: List<contracts.models.Ride>): FakeServer = FakeServer().apply {
        onJson("GET /rides", rides)
        onJson("GET /reservations", listOf(testReservation(id = 1, carId = 1), testReservation(id = 2, carId = 2)))
        onJson("GET /cars/1", testCar(id = 1))
        onJson("GET /cars/2", testCar(id = 2, brand = "Tesla", model = "Model 3", licensePlate = "XY-456-Z"))
    }

    private fun viewModel(server: FakeServer) =
        RideHistoryViewModel(RideRepository(server.client), ReservationRepository(server.client), CarRepository(server.client))

    private suspend fun RideHistoryViewModel.loaded() = uiState.first { it !is RideHistoryUiState.Loading }

    @Test
    fun `alleen afgeronde ritten komen in de geschiedenis`() = runTest {
        val rides = listOf(completed(1, 1, Start, 10_000.0), testRide(id = 2, reservationId = 2, status = RideStatus.IN_PROGRESS))
        val viewModel = viewModel(server(rides))

        val state = viewModel.loaded() as RideHistoryUiState.Success

        assertEquals(listOf(1), state.rides.map { it.id })
    }

    @Test
    fun `zonder afgeronde ritten is de status Empty`() = runTest {
        val viewModel = viewModel(server(listOf(testRide(status = RideStatus.IN_PROGRESS))))

        assertEquals(RideHistoryUiState.Empty, viewModel.loaded())
    }

    @Test
    fun `ritten krijgen auto en kenteken en de nieuwste staat bovenaan`() = runTest {
        val rides = listOf(completed(1, 1, Start, 31_400.0), completed(2, 2, Start + 24.hours, 88_000.0))
        val viewModel = viewModel(server(rides))

        val state = viewModel.loaded() as RideHistoryUiState.Success

        assertEquals(listOf(2, 1), state.rides.map { it.id })
        assertEquals("Tesla Model 3", state.rides.first().carName)
        assertEquals("XY-456-Z", state.rides.first().licensePlate)
        assertEquals("Toyota Yaris", state.rides.last().carName)
    }

    @Test
    fun `de totale afstand is de som van de afgeronde ritten`() = runTest {
        val rides = listOf(completed(1, 1, Start, 31_400.0), completed(2, 2, Start + 24.hours, 88_000.0))
        val viewModel = viewModel(server(rides))

        val state = viewModel.loaded() as RideHistoryUiState.Success

        assertEquals(119_400, state.totalDistanceM)
    }

    @Test
    fun `een serverfout geeft Error en opnieuw laden herstelt`() = runTest {
        val server = server(emptyList()).apply { on("GET /rides", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)
        assertEquals(RideHistoryUiState.Error(Res.string.load_error_server), viewModel.loaded())

        server.onJson("GET /rides", listOf(completed(1, 1, Start, 1_000.0)))
        viewModel.refresh()

        assertTrue(viewModel.uiState.first { it is RideHistoryUiState.Success } is RideHistoryUiState.Success)
    }

    @Test
    fun `een falende auto geeft een lege naam in plaats van een fout voor het hele scherm`() = runTest {
        val rides = listOf(completed(1, 1, Start, 31_400.0), completed(2, 2, Start + 24.hours, 88_000.0))
        val server = server(rides).apply { on("GET /cars/2", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)

        val state = viewModel.loaded() as RideHistoryUiState.Success

        assertEquals(listOf("", "Toyota Yaris"), state.rides.map { it.carName })
        assertEquals(listOf("", "AB-123-C"), state.rides.map { it.licensePlate })
    }

    @Test
    fun `een netwerkfout bij een auto geeft ook een lege naam`() = runTest {
        val server = server(listOf(completed(1, 1, Start, 31_400.0))).apply { fail("GET /cars/1") }
        val viewModel = viewModel(server)

        val state = viewModel.loaded() as RideHistoryUiState.Success

        assertEquals("", state.rides.single().carName)
    }

    @Test
    fun `een fout bij de ritten blijft een echte fout`() = runTest {
        val server = server(emptyList()).apply { on("GET /rides", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)

        assertEquals(RideHistoryUiState.Error(Res.string.load_error_unauthorized), viewModel.loaded())
    }

    @Test
    fun `een netwerkfout bij de reserveringen geeft Error met de netwerkmelding`() = runTest {
        val server = server(listOf(completed(1, 1, Start, 1_000.0))).apply { fail("GET /reservations") }
        val viewModel = viewModel(server)

        assertEquals(RideHistoryUiState.Error(Res.string.load_error_network), viewModel.loaded())
    }

    @Test
    fun `een tweede refresh annuleert de eerste`() = runTest {
        val server = server(listOf(completed(1, 1, Start, 1_000.0)))
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        server.gate = gate
        val viewModel = viewModel(server)

        viewModel.refresh()
        gate.complete(Unit)

        viewModel.loaded()
        assertEquals(1, server.answers.count { it == "GET /rides" })
    }
}
