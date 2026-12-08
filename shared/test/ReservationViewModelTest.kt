import contracts.models.Reservation
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.viewmodels.ReservationError
import nl.carsharing.app.ui.viewmodels.ReservationUiState
import nl.carsharing.app.ui.viewmodels.ReservationViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// ==================== Test data ====================

private val From = LocalDateTime(2027, 1, 10, 10, 0)
private val Until = LocalDateTime(2027, 1, 11, 10, 0)

// ==================== 1. ViewModel: ReservationViewModel (S03) ====================

@OptIn(ExperimentalCoroutinesApi::class)
class ReservationViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun server(): FakeServer = FakeServer().apply {
        onJson("GET /cars/1", testCar())
        onJson("GET /cars/1/rental-terms", testTerms(pricePerDay = 45.0))
    }

    private fun viewModel(server: FakeServer) =
        ReservationViewModel(CarRepository(server.client), ReservationRepository(server.client), carId = 1)

    private suspend fun ReservationViewModel.loaded(): ReservationUiState.Success =
        uiState.first { it !is ReservationUiState.Loading } as ReservationUiState.Success

    // ---------- laden ----------

    @Test
    fun `laden toont de auto met prijs per dag`() = runTest {
        val viewModel = viewModel(server())

        val state = viewModel.loaded()

        assertEquals("Toyota Yaris", state.car.name)
        assertEquals("AB-123-C", state.car.licensePlate)
        assertEquals(45.0, state.car.pricePerDay)
    }

    @Test
    fun `laden van een onbekende auto geeft een fout en opnieuw proberen herstelt`() = runTest {
        val server = server().apply { on("GET /cars/1", HttpStatusCode.NotFound) }
        val viewModel = viewModel(server)

        val error = viewModel.uiState.first { it !is ReservationUiState.Loading }
        assertEquals(ReservationUiState.Error(Res.string.load_error_not_found), error)

        server.onJson("GET /cars/1", testCar())
        viewModel.retry()
        assertIs<ReservationUiState.Success>(viewModel.uiState.first { it is ReservationUiState.Success })
    }

    // ---------- onConfirm ----------

    @Test
    fun `bevestigen zet de bevestiging met de prijs van de server`() = runTest {
        val server = server().apply {
            onJson<Reservation>("POST /reservations", testReservation(totalPrice = 90.0), HttpStatusCode.Created)
        }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)

        viewModel.onConfirm()

        val state = viewModel.uiState.first { it is ReservationUiState.Success && it.confirmation != null } as ReservationUiState.Success
        assertEquals(90.0, state.confirmation?.totalPrice)
        assertFalse(state.submitting)
        assertNull(state.error)
        assertTrue(server.bodyOf("POST /reservations")!!.contains("\"carId\":1"))
    }

    @Test
    fun `een overlappende reservering geeft de fout Overlap`() = runTest {
        val server = server().apply { on("POST /reservations", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)

        viewModel.onConfirm()

        val state = viewModel.uiState.first { it is ReservationUiState.Success && it.error != null } as ReservationUiState.Success
        assertEquals(ReservationError.Overlap, state.error)
        assertNull(state.confirmation)
        assertFalse(state.submitting)
    }

    @Test
    fun `een ongeldige periode volgens de server geeft de fout Period`() = runTest {
        val server = server().apply { on("POST /reservations", HttpStatusCode.BadRequest) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)

        viewModel.onConfirm()

        val state = viewModel.uiState.first { it is ReservationUiState.Success && it.error != null } as ReservationUiState.Success
        assertEquals(ReservationError.Period, state.error)
    }

    @Test
    fun `dubbel klikken tijdens het versturen stuurt maar een verzoek`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val server = server().apply {
            onJson<Reservation>("POST /reservations", testReservation(), HttpStatusCode.Created)
        }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)
        server.gate = gate

        viewModel.onConfirm()
        viewModel.onConfirm()
        assertTrue((viewModel.uiState.value as ReservationUiState.Success).submitting)
        gate.complete(Unit)

        viewModel.uiState.first { it is ReservationUiState.Success && it.confirmation != null }
        assertEquals(1, server.calls.count { it == "POST /reservations" })
    }

    @Test
    fun `bevestigen zonder geldige periode doet niets`() = runTest {
        val server = server()
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(Until)
        viewModel.onEndChange(From)

        viewModel.onConfirm()

        assertTrue(server.calls.none { it.startsWith("POST") })
    }

    @Test
    fun `een periode wijzigen wist de fout`() = runTest {
        val server = server().apply { on("POST /reservations", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)
        viewModel.onConfirm()
        viewModel.uiState.first { it is ReservationUiState.Success && it.error != null }

        viewModel.onEndChange(Until.let { LocalDateTime(2027, 1, 12, 10, 0) })

        assertNull((viewModel.uiState.value as ReservationUiState.Success).error)
    }

    @Test
    fun `de bevestiging sluiten haalt de bevestiging weg`() = runTest {
        val server = server().apply {
            onJson<Reservation>("POST /reservations", testReservation(), HttpStatusCode.Created)
        }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onStartChange(From)
        viewModel.onEndChange(Until)
        viewModel.onConfirm()
        viewModel.uiState.first { it is ReservationUiState.Success && it.confirmation != null }

        viewModel.onDismissConfirmation()

        assertNull((viewModel.uiState.value as ReservationUiState.Success).confirmation)
        assertNotNull(viewModel.uiState.value)
    }

    // ---------- fouten ----------

    private suspend fun ReservationViewModel.confirmAndAwaitError(): ReservationUiState.Success {
        loaded()
        onStartChange(From)
        onEndChange(Until)
        onConfirm()
        return uiState.first { it is ReservationUiState.Success && it.error != null } as ReservationUiState.Success
    }

    @Test
    fun `een 401 bij bevestigen geeft de fout Unauthorized`() = runTest {
        val server = server().apply { on("POST /reservations", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)

        assertEquals(ReservationError.Unauthorized, viewModel.confirmAndAwaitError().error)
    }

    @Test
    fun `een netwerkfout bij bevestigen geeft de fout Network en is opnieuw te proberen`() = runTest {
        val server = server().apply { fail("POST /reservations") }
        val viewModel = viewModel(server)

        val state = viewModel.confirmAndAwaitError()

        assertEquals(ReservationError.Network, state.error)
        assertFalse(state.submitting)
        assertTrue(state.canConfirm)
    }

    @Test
    fun `een netwerkfout bij laden geeft Error met de netwerkmelding`() = runTest {
        val server = server().apply { fail("GET /cars/1/rental-terms") }
        val viewModel = viewModel(server)

        assertEquals(ReservationUiState.Error(Res.string.load_error_network), viewModel.uiState.first { it !is ReservationUiState.Loading })
    }

    @Test
    fun `een tweede retry annuleert de eerste`() = runTest {
        val server = server()
        val gate = CompletableDeferred<Unit>()
        server.gate = gate
        val viewModel = viewModel(server)

        viewModel.retry()
        gate.complete(Unit)

        viewModel.loaded()
        assertEquals(1, server.answers.count { it == "GET /cars/1" })
    }
}
