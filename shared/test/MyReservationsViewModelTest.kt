import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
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
import nl.carsharing.app.ui.models.MyReservationStatus
import nl.carsharing.app.ui.viewmodels.MyReservationsUiState
import nl.carsharing.app.ui.viewmodels.MyReservationsViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

// ==================== 1. ViewModel: MyReservationsViewModel (S06) ====================

@OptIn(ExperimentalCoroutinesApi::class)
class MyReservationsViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun server(
        reservations: List<Reservation> = listOf(testReservation(id = 1), testReservation(id = 2, carId = 2, start = End + 24.hours, end = End + 48.hours)),
        activeRide: Ride? = null
    ): FakeServer = FakeServer().apply {
        onJson("GET /reservations", reservations)
        if (activeRide == null) on("GET /rides/active", HttpStatusCode.NoContent) else onJson("GET /rides/active", activeRide)
        onJson("GET /cars/1", testCar(id = 1))
        onJson("GET /cars/2", testCar(id = 2, brand = "Tesla", model = "Model 3", licensePlate = "XY-456-Z"))
    }

    private fun viewModel(server: FakeServer) = MyReservationsViewModel(
        ReservationRepository(server.client), RideRepository(server.client), CarRepository(server.client)
    )

    private suspend fun MyReservationsViewModel.loaded(): MyReservationsUiState.Success =
        uiState.first { it is MyReservationsUiState.Success } as MyReservationsUiState.Success

    // ---------- refresh ----------

    @Test
    fun `zonder reserveringen en zonder lopende rit is de status Empty`() = runTest {
        val viewModel = viewModel(server(reservations = emptyList()))

        assertEquals(MyReservationsUiState.Empty, viewModel.uiState.first { it !is MyReservationsUiState.Loading })
    }

    @Test
    fun `reserveringen krijgen de naam van hun auto`() = runTest {
        val viewModel = viewModel(server())

        val state = viewModel.loaded()

        assertEquals(listOf("Toyota Yaris", "Tesla Model 3"), state.reservations.map { it.carName })
        assertNull(state.activeRide)
    }

    @Test
    fun `een lopende rit wordt getoond met de naam van de auto`() = runTest {
        val viewModel = viewModel(server(activeRide = testRide(id = 7, reservationId = 1)))

        val state = viewModel.loaded()

        assertEquals(7, state.activeRide?.id)
        assertEquals("Toyota Yaris", state.activeRide?.carName)
    }

    @Test
    fun `een lopende rit zonder reserveringen is geen Empty`() = runTest {
        val viewModel = viewModel(server(reservations = emptyList(), activeRide = testRide()))

        assertIs<MyReservationsUiState.Success>(viewModel.uiState.first { it !is MyReservationsUiState.Loading })
    }

    @Test
    fun `een serverfout bij laden geeft Error`() = runTest {
        val server = server().apply { on("GET /reservations", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is MyReservationsUiState.Loading }

        assertEquals(MyReservationsUiState.Error(Res.string.load_error_server), state)
    }

    // ---------- onCancel ----------

    @Test
    fun `annuleren vervangt de reservering door het antwoord van de server`() = runTest {
        val server = server().apply {
            onJson<Reservation>("PATCH /reservations/1/cancel", testReservation(id = 1, status = ReservationStatus.CANCELLED))
        }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onCancel(1)

        val state = viewModel.uiState.first {
            it is MyReservationsUiState.Success && it.busyReservationId == null &&
                it.reservations.any { r -> r.id == 1 && r.status == MyReservationStatus.Cancelled }
        } as MyReservationsUiState.Success
        assertNull(state.actionError)
        assertEquals(2, state.reservations.first().id)
    }

    @Test
    fun `een annuleerfout wordt een actionError en laat de lijst ongewijzigd`() = runTest {
        val server = server().apply { on("PATCH /reservations/1/cancel", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onCancel(1)

        val state = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.my_reservations_error_cancel, state.actionError)
        assertEquals(MyReservationStatus.Confirmed, state.reservations.first { it.id == 1 }.status)
        assertNull(state.busyReservationId)

        viewModel.onActionErrorShown()
        assertNull((viewModel.uiState.value as MyReservationsUiState.Success).actionError)
    }

    // ---------- onStartRide ----------

    @Test
    fun `een rit starten zet rideStarted en onNavigated zet het terug`() = runTest {
        val server = server().apply { onJson<Ride>("POST /reservations/1/rides", testRide(), HttpStatusCode.Created) }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onStartRide(1)

        viewModel.uiState.first { it is MyReservationsUiState.Success && it.rideStarted }
        viewModel.onNavigated()
        assertFalse((viewModel.uiState.value as MyReservationsUiState.Success).rideStarted)
    }

    @Test
    fun `een mislukte start geeft een actionError zonder rideStarted`() = runTest {
        val server = server().apply { on("POST /reservations/1/rides", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onStartRide(1)

        val state = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.my_reservations_error_start, state.actionError)
        assertFalse(state.rideStarted)
    }

    @Test
    fun `tijdens een actie wordt een tweede actie genegeerd`() = runTest {
        val server = server().apply { on("PATCH /reservations/1/cancel", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        server.gate = gate

        viewModel.onCancel(1)
        viewModel.onCancel(2)
        assertEquals(1, (viewModel.uiState.value as MyReservationsUiState.Success).busyReservationId)
        gate.complete(Unit)

        viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null }
        assertTrue(server.calls.none { it.contains("reservations/2/cancel") })
    }
}
