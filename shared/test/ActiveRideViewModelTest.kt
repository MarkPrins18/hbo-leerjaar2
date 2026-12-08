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

    private fun viewModel(server: FakeServer) =
        ActiveRideViewModel(RideRepository(server.client), ReservationRepository(server.client), CarRepository(server.client))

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
        assertTrue(server.bodyOf("PATCH /rides/5/finish")!!.contains("\"distanceM\":42300.0"))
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
}
