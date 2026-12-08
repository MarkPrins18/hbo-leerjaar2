import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import nl.carsharing.app.api.ApiStatusException
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.viewmodels.attempt
import nl.carsharing.app.ui.viewmodels.attemptOrNull
import nl.carsharing.app.ui.viewmodels.load
import nl.carsharing.app.ui.viewmodels.loadErrorFor
import org.jetbrains.compose.resources.StringResource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

// ==================== 1. Foutmeldingen: loadErrorFor ====================

class LoadErrorForTest {

    @Test
    fun `401 geeft de sessiemelding`() {
        assertEquals(Res.string.load_error_unauthorized, loadErrorFor(ApiStatusException(401)))
    }

    @Test
    fun `404 geeft niet gevonden`() {
        assertEquals(Res.string.load_error_not_found, loadErrorFor(ApiStatusException(404)))
    }

    @Test
    fun `500 en andere statussen geven de servermelding`() {
        assertEquals(Res.string.load_error_server, loadErrorFor(ApiStatusException(500)))
        assertEquals(Res.string.load_error_server, loadErrorFor(ApiStatusException(418)))
    }

    @Test
    fun `een IOException geeft de netwerkmelding`() {
        assertEquals(Res.string.load_error_network, loadErrorFor(IOException("weg")))
    }

    @Test
    fun `een onbekende fout geeft de servermelding`() {
        assertEquals(Res.string.load_error_server, loadErrorFor(IllegalStateException()))
    }
}

// ==================== 2. attempt en attemptOrNull ====================

class AttemptTest {

    @Test
    fun `attempt geeft null bij succes en de gemapte fout bij een exception`() = runTest {
        assertNull(attempt({ it.message }) { })
        assertEquals("kapot", attempt({ it.message }) { throw IllegalStateException("kapot") })
    }

    @Test
    fun `attempt gooit een CancellationException opnieuw`() = runTest {
        assertFailsWith<CancellationException> { attempt({ it.message }) { throw CancellationException("stop") } }
        Unit
    }

    @Test
    fun `attemptOrNull geeft het resultaat of null`() = runTest {
        assertEquals(5, attemptOrNull { 5 })
        assertNull(attemptOrNull<Int> { throw IOException("weg") })
    }

    @Test
    fun `attemptOrNull gooit een CancellationException opnieuw`() = runTest {
        assertFailsWith<CancellationException> { attemptOrNull<Int> { throw CancellationException("stop") } }
        Unit
    }
}

// ==================== 3. load ====================

@OptIn(ExperimentalCoroutinesApi::class)
class LoadTest {

    private class TestViewModel : ViewModel()

    private val state = MutableStateFlow("oud")
    private val error: (StringResource) -> String = { "fout" }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `met een laadstate wordt die eerst getoond en daarna het resultaat`() = runTest {
        val gate = CompletableDeferred<Unit>()

        val job = TestViewModel().load(state, "laden", error) { gate.await(); "nieuw" }
        assertEquals("laden", state.value)
        gate.complete(Unit)
        job.join()

        assertEquals("nieuw", state.value)
    }

    @Test
    fun `met een laadstate wordt een fout de foutstate`() = runTest {
        TestViewModel().load(state, "laden", error) { throw ApiStatusException(500) }.join()

        assertEquals("fout", state.value)
    }

    @Test
    fun `zonder laadstate blijft de oude state staan tijdens het laden en bij een fout`() = runTest {
        val gate = CompletableDeferred<Unit>()

        val job = TestViewModel().load(state, null, error) { gate.await(); throw IOException("weg") }
        assertEquals("oud", state.value)
        gate.complete(Unit)
        job.join()

        assertEquals("oud", state.value)
    }

    @Test
    fun `zonder laadstate wordt het resultaat gemerged met de actuele state`() = runTest {
        val gate = CompletableDeferred<Unit>()

        val job = TestViewModel().load(state, null, error, merge = { current, loaded -> "$current+$loaded" }) { gate.await(); "nieuw" }
        state.value = "actie"
        gate.complete(Unit)
        job.join()

        assertEquals("actie+nieuw", state.value)
    }

    @Test
    fun `een geannuleerde load verandert de state niet`() = runTest {
        val gate = CompletableDeferred<Unit>()

        val job = TestViewModel().load(state, "laden", error) { gate.await(); "nieuw" }
        job.cancel()
        gate.complete(Unit)
        job.join()

        assertTrue(job.isCancelled)
        assertEquals("laden", state.value)
    }
}
