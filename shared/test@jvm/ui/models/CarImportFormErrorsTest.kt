package nl.carsharing.app.ui.models

import nl.carsharing.app.sample.SampleCars
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarImportFormErrorsTest {
    @Test
    fun `valid form has no errors`() {
        val errors = SampleCars.importForm.errors()

        assertTrue(errors.none)
    }

    @Test
    fun `license plate without dashes and in lower case is accepted, but not too short`() {
        assertNull(SampleCars.importForm.copy(licensePlate = "ab123c").errors().licensePlate)
        assertEquals(FieldError.LicensePlate, SampleCars.importForm.copy(licensePlate = "AB-123").errors().licensePlate)
    }

    @Test
    fun `fuel capacity on the limit is allowed, outside it is not`() {
        val outOfRange = FieldError.OutOfRange(0.01, 9999.99)

        assertNull(SampleCars.importForm.copy(capacity = "0,01").errors().capacity)
        assertNull(SampleCars.importForm.copy(capacity = "9999,99").errors().capacity)
        assertEquals(outOfRange, SampleCars.importForm.copy(capacity = "0").errors().capacity)
        assertEquals(outOfRange, SampleCars.importForm.copy(capacity = "10000").errors().capacity)
    }

    @Test
    fun `empty form shows no errors yet but is not complete`() {
        val form = CarImportForm()

        assertTrue(form.errors().none)
        assertFalse(form.isComplete)
    }
}
