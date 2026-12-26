package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.sample.SampleSearch
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFiltersWithoutExpiredPeriodTest {

    private val filters = SampleSearch.lastSearch
    private val withoutPeriod = filters.copy(startTime = null, endTime = null)

    @Test
    fun `periode in de toekomst blijft staan`() {
        val now = LocalDateTime(2026, 11, 20, 9, 59)

        val result = filters.withoutExpiredPeriod(now)

        assertEquals(filters, result)
    }

    @Test
    fun `periode die nu begint valt weg en de andere filters blijven`() {
        val now = LocalDateTime(2026, 11, 20, 10, 0)

        val result = filters.withoutExpiredPeriod(now)

        assertEquals(withoutPeriod, result)
    }

    @Test
    fun `filters zonder periode blijven gelijk`() {
        val now = LocalDateTime(2026, 11, 20, 10, 0)

        val result = withoutPeriod.withoutExpiredPeriod(now)

        assertEquals(withoutPeriod, result)
    }
}
