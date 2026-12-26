package nl.carsharing.app.ui.models

import nl.carsharing.app.sample.SampleCars
import kotlin.test.Test
import kotlin.test.assertEquals

class MyCarItemRentalStatusTest {
    private val car = SampleCars.myCars.first()

    @Test
    fun `a car is only rentable with rental terms and a location`() {
        assertEquals(RentalStatus.ForRent, car.copy(hasLocation = true).rentalStatus)
        assertEquals(RentalStatus.NoLocation, car.copy(hasLocation = false).rentalStatus)
        assertEquals(RentalStatus.NoTerms, car.copy(terms = null, hasLocation = true).rentalStatus)
        assertEquals(RentalStatus.NoTerms, car.copy(terms = null, hasLocation = false).rentalStatus)
    }
}
