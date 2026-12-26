package nl.carsharing.app.ui.viewmodels

import nl.carsharing.app.sample.SampleRentalTerms
import nl.carsharing.app.ui.models.FieldError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RentalTermsFormErrorsTest {

    private val form = SampleRentalTerms.form
    private val priceRange = FieldError.OutOfRange(0.01, 999999.99)

    private fun priceError(price: String) = form.copy(pricePerDay = price).errors(required = true).pricePerDay

    @Test
    fun `price on the limits is valid, with comma or dot`() {
        assertNull(priceError("0,01"))
        assertNull(priceError("999999.99"))
    }

    @Test
    fun `price outside the limits or not a number gives an error`() {
        assertEquals(priceRange, priceError("0"))
        assertEquals(priceRange, priceError("1000000"))
        assertEquals(FieldError.NotANumber, priceError("1,2,3"))
    }

    @Test
    fun `locations of 255 characters are valid, 256 is not`() {
        val longest = "a".repeat(255)
        val tooLong = "a".repeat(256)

        assertTrue(form.copy(pickupLocation = longest, returnLocation = longest).errors(required = true).none)
        val errors = form.copy(pickupLocation = tooLong, returnLocation = tooLong).errors(required = true)

        assertEquals(FieldError.TooLong(255), errors.pickupLocation)
        assertEquals(FieldError.TooLong(255), errors.returnLocation)
    }

    @Test
    fun `empty new form has no errors`() {
        assertTrue(RentalTermsForm().errors(required = false).none)
    }

    @Test
    fun `for existing terms price and pickup location are required`() {
        val errors = RentalTermsForm().errors(required = true)

        assertEquals(FieldError.Required, errors.pricePerDay)
        assertEquals(FieldError.Required, errors.pickupLocation)
        assertNull(errors.returnLocation)
    }
}
