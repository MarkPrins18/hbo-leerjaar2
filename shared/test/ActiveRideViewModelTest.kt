import contracts.models.Ride
import contracts.models.RideStatus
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
import nl.carsharing.app.api.RideTracker
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.viewmodels.ActiveRideUiState
import nl.carsharing.app.ui.viewmodels.ActiveRideViewModel
import nl.carsharing.app.ui.viewmodels.FinishState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

// ==================== 1. ViewModel: ActiveRideViewModel (S07) ====================

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveRideViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun server(): FakeServer = FakeServer().apply {
        onJson<Ride>("GET /rides/active", testRide(id = 5, reservationId = 1))
        onJson("GET /reservations", listOf(testReservation(id = 1)))
        onJson("GET /cars/1", testCar())
    }

    private val tracker = RideTracker()

    private fun viewModel(server: FakeServer) =
        ActiveRideViewModel(RideRepository(server.client), ReservationRepository(server.client), CarRepository(server.client), tracker)

    private suspend fun ActiveRideViewModel.loaded(): ActiveRideUiState.Success =
        uiState.first { it is ActiveRideUiState.Success } as ActiveRideUiState.Success

    private val finishedRide = testRide(
        id = 5, end = Start + 30.minutes, status = RideStatus.COMPLETED, distanceM = 42_300.0, bonusPoints = 12
    )

    // ---------- laden ----------

    @Test
    fun `een 204 geeft NoActiveRide`() = runTest {
        val server = server().apply { on("GET /rides/active", HttpStatusCode.NoContent) }
        val viewModel = viewModel(server)

        assertEquals(ActiveRideUiState.NoActiveRide, viewModel.uiState.first { it !is ActiveRideUiState.Loading })
    }

    @Test
    fun `laden toont de auto en het einde van de reservering`() = runTest {
        val viewModel = viewModel(server())

        val state = viewModel.loaded()

        assertEquals(5, state.rideId)
        assertEquals("Toyota Yaris", state.ride.carName)
        assertEquals("AB-123-C", state.ride.licensePlate)
        assertEquals(FinishState.Idle, state.finish)
    }

    @Test
    fun `een serverfout bij laden geeft Error en opnieuw proberen herstelt`() = runTest {
        val server = server().apply { on("GET /rides/active", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)
        assertEquals(
            ActiveRideUiState.Error(Res.string.load_error_server),
            viewModel.uiState.first { it !is ActiveRideUiState.Loading }
        )

        server.onJson<Ride>("GET /rides/active", testRide(id = 5, reservationId = 1))
        viewModel.retry()

        assertIs<ActiveRideUiState.Success>(viewModel.loaded())
    }

    // ---------- afronden ----------

    @Test
    fun `de afrondstroom gaat van Idle via Confirming en Submitting naar Done`() = runTest {
        val server = server().apply { onJson<Ride>("PATCH /rides/5/finish", finishedRide) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        fun finish() = (viewModel.uiState.value as ActiveRideUiState.Success).finish

        viewModel.onFinishClick()
        assertEquals(FinishState.Confirming, finish())

        viewModel.onDismissFinish()
        assertEquals(FinishState.Idle, finish())

        viewModel.onFinishClick()
        val gate = CompletableDeferred<Unit>()
        server.gate = gate
        viewModel.onConfirmFinish()
        assertEquals(FinishState.Submitting, finish())
        gate.complete(Unit)

        val done = viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Done }
        val result = ((done as ActiveRideUiState.Success).finish as FinishState.Done).result
        assertEquals("Toyota Yaris", result.carName)
        assertEquals(42_300, result.distanceM)
        assertEquals(12, result.bonusPoints)
        assertTrue(server.bodyOf("PATCH /rides/5/finish")!!.contains("\"distanceM\":0.0"))
    }

    @Test
    fun `een mislukte afronding geeft Failed en opnieuw bevestigen kan`() = runTest {
        val server = server().apply { on("PATCH /rides/5/finish", HttpStatusCode.InternalServerError) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()

        viewModel.onConfirmFinish()

        val failed = viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Failed }
        assertEquals(FinishState.Failed(Res.string.active_ride_error_finish), (failed as ActiveRideUiState.Success).finish)

        server.onJson<Ride>("PATCH /rides/5/finish", finishedRide)
        viewModel.onConfirmFinish()
        viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Done }
    }

    @Test
    fun `een 409 bij afronden geeft de melding dat de rit al afgerond is`() = runTest {
        val server = server().apply { on("PATCH /rides/5/finish", HttpStatusCode.Conflict) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()

        viewModel.onConfirmFinish()

        val failed = viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Failed }
        assertEquals(FinishState.Failed(Res.string.active_ride_error_conflict), (failed as ActiveRideUiState.Success).finish)
    }

    @Test
    fun `het resultaat sluiten laat geen lopende rit over`() = runTest {
        val server = server().apply { onJson<Ride>("PATCH /rides/5/finish", finishedRide) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()
        viewModel.onConfirmFinish()
        viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Done }

        viewModel.onCloseResult()

        assertEquals(ActiveRideUiState.NoActiveRide, viewModel.uiState.value)
    }

    @Test
    fun `een lege tracker stuurt nulwaarden mee in het afrondverzoek`() = runTest {
        val server = server().apply { onJson<Ride>("PATCH /rides/5/finish", finishedRide) }
        val viewModel = viewModel(server)
        val state = viewModel.loaded()
        viewModel.onFinishClick()

        viewModel.onConfirmFinish()

        viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Done }
        val body = server.bodyOf("PATCH /rides/5/finish")!!
        assertEquals(0, state.stats.distanceM)
        assertEquals(0.0, state.summary.latitude)
        assertTrue(body.contains("\"distanceM\":0.0"))
        assertTrue(body.contains("\"avgAcceleration\":0.0"))
        assertTrue(body.contains("\"latitude\":0.0"))
    }

    @Test
    fun `een tweede bevestiging tijdens het versturen wordt genegeerd`() = runTest {
        val server = server().apply { onJson<Ride>("PATCH /rides/5/finish", finishedRide) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()
        val gate = server.hold("PATCH /rides/5/finish")

        viewModel.onConfirmFinish()
        viewModel.onConfirmFinish()
        gate.complete(Unit)

        viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Done }
        assertEquals(1, server.calls.count { it == "PATCH /rides/5/finish" })
    }

    @Test
    fun `een tweede retry annuleert de eerste`() = runTest {
        val server = server()
        val gate = CompletableDeferred<Unit>()
        server.gate = gate
        val viewModel = viewModel(server)

        viewModel.retry()
        gate.complete(Unit)

        assertIs<ActiveRideUiState.Success>(viewModel.loaded())
        assertEquals(1, server.answers.count { it == "GET /rides/active" })
    }

    @Test
    fun `een ontbrekende reservering geeft een eigen foutmelding`() = runTest {
        val server = server().apply { onJson("GET /reservations", listOf(testReservation(id = 99))) }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is ActiveRideUiState.Loading }

        assertEquals(ActiveRideUiState.Error(Res.string.active_ride_error_reservation_missing), state)
    }

    @Test
    fun `een falende auto bij laden blijft een echte fout`() = runTest {
        val server = server().apply { on("GET /cars/1", HttpStatusCode.NotFound) }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is ActiveRideUiState.Loading }

        assertEquals(ActiveRideUiState.Error(Res.string.load_error_not_found), state)
    }

    // ---------- fouten ----------

    @Test
    fun `een netwerkfout bij laden geeft Error met de netwerkmelding`() = runTest {
        val server = server().apply { fail("GET /rides/active") }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is ActiveRideUiState.Loading }

        assertEquals(ActiveRideUiState.Error(Res.string.load_error_network), state)
    }

    @Test
    fun `een 401 bij laden geeft de sessiemelding`() = runTest {
        val server = server().apply { on("GET /rides/active", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)

        val state = viewModel.uiState.first { it !is ActiveRideUiState.Loading }

        assertEquals(ActiveRideUiState.Error(Res.string.load_error_unauthorized), state)
    }

    @Test
    fun `een 401 bij afronden geeft de sessiemelding`() = runTest {
        val server = server().apply { on("PATCH /rides/5/finish", HttpStatusCode.Unauthorized) }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()

        viewModel.onConfirmFinish()

        val failed = viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Failed }
        assertEquals(FinishState.Failed(Res.string.load_error_unauthorized), (failed as ActiveRideUiState.Success).finish)
    }

    @Test
    fun `een netwerkfout bij afronden geeft Failed met de netwerkmelding`() = runTest {
        val server = server().apply { fail("PATCH /rides/5/finish") }
        val viewModel = viewModel(server)
        viewModel.loaded()
        viewModel.onFinishClick()

        viewModel.onConfirmFinish()

        val failed = viewModel.uiState.first { it is ActiveRideUiState.Success && it.finish is FinishState.Failed }
        assertEquals(FinishState.Failed(Res.string.load_error_network), (failed as ActiveRideUiState.Success).finish)
    }

    // ---------- resultaat sluiten ----------

    @Test
    fun `het resultaat sluiten doet niets zolang er geen resultaat is`() = runTest {
        val viewModel = viewModel(server())
        val loaded = viewModel.loaded()

        viewModel.onCloseResult()
        assertEquals(loaded, viewModel.uiState.value)

        viewModel.onFinishClick()
        viewModel.onCloseResult()
        assertEquals(loaded.copy(finish = FinishState.Confirming), viewModel.uiState.value)
    }

    @Test
    fun `het resultaat sluiten laat Error en NoActiveRide ongemoeid`() = runTest {
        val server = server().apply { on("GET /rides/active", HttpStatusCode.NoContent) }
        val viewModel = viewModel(server)
        viewModel.uiState.first { it !is ActiveRideUiState.Loading }

        viewModel.onCloseResult()

        assertEquals(ActiveRideUiState.NoActiveRide, viewModel.uiState.value)
    }
}
