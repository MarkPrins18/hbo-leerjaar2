import contracts.models.ReservationStatus
import contracts.models.RideStatus
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import nl.carsharing.app.ui.models.MyReservationItem
import nl.carsharing.app.ui.models.MyReservationStatus
import nl.carsharing.app.ui.models.RideHistoryItem
import nl.carsharing.app.ui.models.sortedForDisplay
import nl.carsharing.app.ui.models.toFinishedRideResult
import nl.carsharing.app.ui.models.toLocal
import nl.carsharing.app.ui.models.toMyReservationItem
import nl.carsharing.app.ui.models.toRideHistoryItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Amsterdam = TimeZone.of("Europe/Amsterdam")

// ==================== 1. Mappers: reservation ====================

class ReservationMapperTest {

    private fun item(status: ReservationStatus = ReservationStatus.CONFIRMED) =
        testReservation(status = status).toMyReservationItem("Toyota Yaris", TimeZone.UTC)

    private fun MyReservationItem.startsAt(now: Instant) = canStart(now, TimeZone.UTC)

    private fun MyReservationItem.cancelsAt(now: Instant) = canCancel(now, TimeZone.UTC)

    @Test
    fun `canStart is waar precies op het begin van de reservering`() {
        assertTrue(item().startsAt(Start))
    }

    @Test
    fun `canStart is waar precies op het einde van de reservering`() {
        assertTrue(item().startsAt(End))
    }

    @Test
    fun `canStart is onwaar een seconde voor het begin`() {
        assertFalse(item().startsAt(Start - 1.seconds))
    }

    @Test
    fun `canStart is onwaar een seconde na het einde`() {
        assertFalse(item().startsAt(End + 1.seconds))
    }

    @Test
    fun `canStart is onwaar als de reservering niet bevestigd is`() {
        assertFalse(item(ReservationStatus.PENDING).startsAt(Start + 1.hours))
        assertFalse(item(ReservationStatus.CANCELLED).startsAt(Start + 1.hours))
    }

    @Test
    fun `canStart veroudert met de tijd zonder nieuwe data`() {
        val item = item()

        assertFalse(item.startsAt(Start - 1.minutes))
        assertTrue(item.startsAt(Start + 1.minutes))
        assertFalse(item.startsAt(End + 1.minutes))
    }

    @Test
    fun `canCancel is waar tot een seconde voor het begin`() {
        assertTrue(item().cancelsAt(Start - 1.seconds))
        assertTrue(item(ReservationStatus.PENDING).cancelsAt(Start - 1.hours))
    }

    @Test
    fun `canCancel is onwaar precies op het begin en daarna`() {
        assertFalse(item().cancelsAt(Start))
        assertFalse(item().cancelsAt(Start + 1.seconds))
        assertFalse(item().cancelsAt(End + 1.hours))
    }

    @Test
    fun `canCancel is onwaar voor een geannuleerde of afgeronde reservering`() {
        assertFalse(item(ReservationStatus.CANCELLED).cancelsAt(Start - 1.hours))
        assertFalse(item(ReservationStatus.COMPLETED).cancelsAt(Start - 1.hours))
    }

    @Test
    fun `starttijd wordt in de gevraagde tijdzone getoond`() {
        val winter = testReservation().toMyReservationItem("Yaris", Amsterdam)
        val summer = testReservation(start = Instant.parse("2027-07-01T10:00:00Z")).toMyReservationItem("Yaris", Amsterdam)

        assertEquals(LocalDateTime(2027, 1, 10, 11, 0), winter.start)
        assertEquals(LocalDateTime(2027, 7, 1, 12, 0), summer.start)
    }

    @Test
    fun `canStart en canCancel rekenen in dezelfde tijdzone als de weergave`() {
        val item = testReservation().toMyReservationItem("Yaris", Amsterdam)

        assertTrue(item.canStart(Start, Amsterdam))
        assertFalse(item.canStart(Start - 1.seconds, Amsterdam))
        assertFalse(item.canCancel(Start, Amsterdam))
        assertTrue(item.canCancel(Start - 1.seconds, Amsterdam))
    }

    @Test
    fun `status wordt vertaald naar de UI-status`() {
        assertEquals(MyReservationStatus.Completed, item(ReservationStatus.COMPLETED).status)
    }

    @Test
    fun `open reserveringen staan voor gesloten en op starttijd`() {
        val later = testReservation(id = 1, start = End, end = End + 1.hours).toMyReservationItem("A", TimeZone.UTC)
        val sooner = testReservation(id = 2).toMyReservationItem("B", TimeZone.UTC)
        val cancelled = testReservation(id = 3, status = ReservationStatus.CANCELLED, start = Start - 48.hours, end = Start - 24.hours)
            .toMyReservationItem("C", TimeZone.UTC)

        val sorted = listOf(cancelled, later, sooner).sortedForDisplay()

        assertEquals(listOf(2, 1, 3), sorted.map { it.id })
    }
}

// ==================== 2. Mappers: ride ====================

class RideMapperTest {

    private fun historyItem(distanceM: Double?, end: Instant?, start: Instant = Start): RideHistoryItem =
        testRide(start = start, end = end, status = RideStatus.COMPLETED, distanceM = distanceM)
            .toRideHistoryItem("Toyota Yaris", "AB-123-C", TimeZone.UTC)

    @Test
    fun `duur wordt uit de instants berekend`() {
        val item = historyItem(26_000.0, Start + 52.minutes)

        assertEquals(52.minutes, item.duration)
    }

    @Test
    fun `duur klopt ook als de zomertijd ingaat tijdens de rit`() {
        val item = testRide(start = Instant.parse("2027-03-28T00:30:00Z"), end = Instant.parse("2027-03-28T01:30:00Z"))
            .toRideHistoryItem("Yaris", "AB-123-C", Amsterdam)

        assertEquals(1.hours, item.duration)
        assertEquals(LocalDateTime(2027, 3, 28, 1, 30), item.start)
        assertEquals(LocalDateTime(2027, 3, 28, 3, 30), item.end)
    }

    @Test
    fun `gemiddelde snelheid wordt uit afstand en duur berekend`() {
        val item = historyItem(26_000.0, Start + 1.hours)

        assertEquals(26, item.avgSpeedKmh)
    }

    @Test
    fun `nul duur geeft gemiddelde snelheid nul`() {
        val item = historyItem(5_000.0, Start)

        assertEquals(Duration.ZERO, item.duration)
        assertEquals(0, item.avgSpeedKmh)
    }

    @Test
    fun `einde voor start geeft duur nul en snelheid nul`() {
        val item = historyItem(5_000.0, Start - 10.minutes)

        assertEquals(Duration.ZERO, item.duration)
        assertEquals(0, item.avgSpeedKmh)
    }

    @Test
    fun `afstand in meters wordt afgerond`() {
        assertEquals(1235, historyItem(1234.5, Start + 1.hours).distanceM)
        assertEquals(1234, historyItem(1234.4, Start + 1.hours).distanceM)
    }

    @Test
    fun `ontbrekende afstand wordt nul`() {
        assertEquals(0, historyItem(null, Start + 1.hours).distanceM)
    }

    @Test
    fun `instant wordt naar lokale tijd omgezet`() {
        assertEquals(LocalDateTime(2027, 1, 10, 11, 0), Start.toLocal(Amsterdam))
    }

    @Test
    fun `afgeronde rit geeft eindtijd afstand en bonuspunten`() {
        val ride = testRide(end = Start + 30.minutes, status = RideStatus.COMPLETED, distanceM = 42_299.6, bonusPoints = 12)

        val result = ride.toFinishedRideResult("Toyota Yaris", TimeZone.UTC)

        assertEquals(LocalDateTime(2027, 1, 10, 10, 30), result.endTime)
        assertEquals(42_300, result.distanceM)
        assertEquals(12, result.bonusPoints)
    }
}
