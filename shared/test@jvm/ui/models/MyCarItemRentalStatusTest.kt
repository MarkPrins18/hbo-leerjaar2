package nl.carsharing.app.ui.models

import nl.carsharing.app.sample.SampleCars
import kotlin.test.Test
import kotlin.test.assertEquals

class MyCarItemRentalStatusTest {
    private val car = SampleCars.myCars.first()

    @Test
    fun `een auto is pas te huur met voorwaarden en een locatie`() {
        assertEquals(RentalStatus.ForRent, car.copy(hasLocation = true).rentalStatus)
        assertEquals(RentalStatus.NoLocation, car.copy(hasLocation = false).rentalStatus)
        assertEquals(RentalStatus.NoTerms, car.copy(terms = null, hasLocation = true).rentalStatus)
        assertEquals(RentalStatus.NoTerms, car.copy(terms = null, hasLocation = false).rentalStatus)
    }
}
