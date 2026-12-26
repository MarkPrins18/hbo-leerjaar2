package nl.carsharing.app.ui.models

import kotlinx.datetime.LocalDateTime
import nl.carsharing.app.sample.SampleSearch
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFiltersWithoutExpiredPeriodTest {

    private val filters = SampleSearch.lastSearch
    private val withoutPeriod = filters.copy(startTime = null, endTime = null)

    @Test
    fun `period in the future stays`() {
        val now = LocalDateTime(2026, 11, 20, 9, 59)

        val result = filters.withoutExpiredPeriod(now)

        assertEquals(filters, result)
    }

    @Test
    fun `period that starts now is removed and the other filters stay`() {
        val now = LocalDateTime(2026, 11, 20, 10, 0)

        val result = filters.withoutExpiredPeriod(now)

        assertEquals(withoutPeriod, result)
    }

    @Test
    fun `filters without a period stay the same`() {
        val now = LocalDateTime(2026, 11, 20, 10, 0)

        val result = withoutPeriod.withoutExpiredPeriod(now)

        assertEquals(withoutPeriod, result)
    }
}
