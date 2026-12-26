package nl.carsharing.app.ui.models

import nl.carsharing.app.sample.SampleCars
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarImportFormErrorsTest {
    @Test
    fun `geldig formulier heeft geen fouten`() {
        val errors = SampleCars.importForm.errors()

        assertTrue(errors.none)
    }

    @Test
    fun `kenteken mag zonder streepjes en in kleine letters, maar niet te kort`() {
        assertNull(SampleCars.importForm.copy(licensePlate = "ab123c").errors().licensePlate)
        assertEquals(FieldError.LicensePlate, SampleCars.importForm.copy(licensePlate = "AB-123").errors().licensePlate)
    }

    @Test
    fun `tankinhoud op de grens mag, erbuiten niet`() {
        val outOfRange = FieldError.OutOfRange(0.01, 9999.99)

        assertNull(SampleCars.importForm.copy(capacity = "0,01").errors().capacity)
        assertNull(SampleCars.importForm.copy(capacity = "9999,99").errors().capacity)
        assertEquals(outOfRange, SampleCars.importForm.copy(capacity = "0").errors().capacity)
        assertEquals(outOfRange, SampleCars.importForm.copy(capacity = "10000").errors().capacity)
    }

    @Test
    fun `leeg formulier toont nog geen fouten maar is niet compleet`() {
        val form = CarImportForm()

        assertTrue(form.errors().none)
        assertFalse(form.isComplete)
    }
}
