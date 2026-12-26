package nl.carsharing.app.ui.models

import contracts.requests.CarChangeDto
import nl.carsharing.app.sample.SampleCars
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ToCarChangeDtoTest {
    @Test
    fun `only changed fields are sent to the server`() {
        val form = SampleCars.detailsForm.copy(color = " Rood ", consumption = "4,2")

        val change = form.toCarChangeDto(SampleCars.yarisCar)

        assertEquals(CarChangeDto(color = "Rood", consumptionCombined = 4.2), change)
    }

    @Test
    fun `same value in another spelling is not a change`() {
        val form = SampleCars.detailsForm.copy(brand = " Toyota ", capacity = "36.00")

        assertFalse(form.hasChanges(SampleCars.yarisCar))
    }
}
