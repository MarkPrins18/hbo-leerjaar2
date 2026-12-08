import contracts.models.Reservation
import contracts.models.ReservationStatus
import contracts.models.Ride
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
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
        val gate = CompletableDeferred<Unit>()
        server.gate = gate

        viewModel.onCancel(1)
        viewModel.onCancel(2)
        assertEquals(1, (viewModel.uiState.value as MyReservationsUiState.Success).busyReservationId)
        gate.complete(Unit)

        viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null }
        assertTrue(server.calls.none { it.contains("reservations/2/cancel") })
    }

    @Test
    fun `een tweede start tijdens een lopende actie wordt genegeerd`() = runTest {
        val server = server().apply { onJson<Ride>("POST /reservations/1/rides", testRide(), HttpStatusCode.Created) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        val gate = server.hold("POST /reservations/1/rides")

        viewModel.onStartRide(1)
        viewModel.onStartRide(1)
        viewModel.onStartRide(2)
        gate.complete(Unit)

        viewModel.uiState.first { it is MyReservationsUiState.Success && it.rideStarted }
        assertEquals(1, server.calls.count { it.startsWith("POST /reservations/") })
    }

    @Test
    fun `onNavigated en onActionErrorShown zijn veilig om vaker aan te roepen`() = runTest {
        val viewModel = viewModel(server())
        val loaded = viewModel.loaded()

        viewModel.onNavigated()
        viewModel.onNavigated()
        viewModel.onActionErrorShown()

        assertEquals(loaded, viewModel.uiState.value)
    }

    @Test
    fun `acties zonder geladen lijst worden genegeerd`() = runTest {
        val server = server().apply { on("GET /reservations", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)
        viewModel.uiState.first { it is MyReservationsUiState.Error }

        viewModel.onCancel(1)
        viewModel.onStartRide(1)

        assertIs<MyReservationsUiState.Error>(viewModel.uiState.value)
        assertTrue(server.calls.none { it.contains("cancel") || it.startsWith("POST") })
    }

    // ---------- fouten ----------

    @Test
    fun `een 401 bij annuleren geeft de sessiemelding`() = runTest {
        val server = server().apply { on("PATCH /reservations/1/cancel", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onCancel(1)

        val state = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.load_error_unauthorized, state.actionError)
    }

    @Test
    fun `een 401 bij starten geeft de sessiemelding`() = runTest {
        val server = server().apply { on("POST /reservations/1/rides", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onStartRide(1)

        val state = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.load_error_unauthorized, state.actionError)
        assertFalse(state.rideStarted)
    }

    @Test
    fun `een netwerkfout bij annuleren geeft de netwerkmelding`() = runTest {
        val server = server().apply { fail("PATCH /reservations/1/cancel") }
        val viewModel = viewModel(server)
        viewModel.loaded()

        viewModel.onCancel(1)

        val state = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.load_error_network, state.actionError)
        assertNull(state.busyReservationId)
    }

    @Test
    fun `een netwerkfout bij laden geeft Error met de netwerkmelding`() = runTest {
        val server = server().apply { fail("GET /reservations") }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is MyReservationsUiState.Loading }

        assertEquals(MyReservationsUiState.Error(Res.string.load_error_network), state)
    }

    @Test
    fun `een falende auto geeft een lege naam in plaats van een fout voor het hele scherm`() = runTest {
        val server = server().apply { on("GET /cars/2", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)

        val state = viewModel.loaded()

        assertEquals(listOf("Toyota Yaris", ""), state.reservations.map { it.carName })
    }

    @Test
    fun `een falende auto bij een lopende rit geeft een lege naam`() = runTest {
        val server = server(activeRide = testRide(id = 7, reservationId = 1)).apply { fail("GET /cars/1") }
        val viewModel = viewModel(server)

        val state = viewModel.loaded()

        assertEquals("", state.activeRide?.carName)
    }

    @Test
    fun `een tweede refresh annuleert de eerste`() = runTest {
        val server = server()
        val gate = CompletableDeferred<Unit>()
        server.gate = gate
        val viewModel = viewModel(server)

        viewModel.refresh()
        gate.complete(Unit)

        viewModel.loaded()
        assertEquals(1, server.answers.count { it == "GET /reservations" })
    }

    // ---------- reload ----------

    @Test
    fun `reload ververst de lijst en laat de oude staan bij een fout`() = runTest {
        val server = server()
        val viewModel = viewModel(server)
        val before = viewModel.loaded()
        server.onJson("GET /reservations", listOf(testReservation(id = 1), testReservation(id = 2, carId = 2), testReservation(id = 3)))

        viewModel.reload()?.join()
        assertEquals(3, (viewModel.uiState.value as MyReservationsUiState.Success).reservations.size)

        server.on("GET /reservations", HttpStatusCode.InternalServerError)
        viewModel.reload()?.join()

        assertEquals(3, (viewModel.uiState.value as MyReservationsUiState.Success).reservations.size)
        assertEquals(before.activeRide, (viewModel.uiState.value as MyReservationsUiState.Success).activeRide)
    }

    @Test
    fun `reload tijdens het eerste laden doet niets`() = runTest {
        val viewModel = viewModel(server().apply { gate = CompletableDeferred() })

        assertNull(viewModel.reload())
        assertEquals(MyReservationsUiState.Loading, viewModel.uiState.value)
    }

    @Test
    fun `reload overschrijft een lopende actie niet`() = runTest {
        val server = server().apply { on("PATCH /reservations/1/cancel", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        val gate = server.hold("PATCH /reservations/1/cancel")
        viewModel.onCancel(1)
        server.onJson("GET /reservations", listOf(testReservation(id = 1), testReservation(id = 2, carId = 2), testReservation(id = 3)))

        viewModel.reload()?.join()

        val during = viewModel.uiState.value as MyReservationsUiState.Success
        assertEquals(3, during.reservations.size)
        assertEquals(1, during.busyReservationId)

        gate.complete(Unit)

        val after = viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null } as MyReservationsUiState.Success
        assertEquals(Res.string.my_reservations_error_cancel, after.actionError)
        assertEquals(3, after.reservations.size)
        assertNull(after.busyReservationId)
    }

    @Test
    fun `een actie starten annuleert een lopende reload`() = runTest {
        val server = server().apply { on("PATCH /reservations/1/cancel", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        val gate = server.hold("GET /reservations")

        val reload = viewModel.reload()
        viewModel.onCancel(1)
        gate.complete(Unit)

        reload?.join()
        viewModel.uiState.first { it is MyReservationsUiState.Success && it.actionError != null }
        assertTrue(reload?.isCancelled == true)
    }
}
