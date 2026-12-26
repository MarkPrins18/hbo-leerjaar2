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
    fun `prijs op de grenzen is geldig, met komma of punt`() {
        assertNull(priceError("0,01"))
        assertNull(priceError("999999.99"))
    }

    @Test
    fun `prijs buiten de grenzen of geen getal geeft een fout`() {
        assertEquals(priceRange, priceError("0"))
        assertEquals(priceRange, priceError("1000000"))
        assertEquals(FieldError.NotANumber, priceError("1,2,3"))
    }

    @Test
    fun `locaties van 255 tekens zijn geldig, 256 niet`() {
        val longest = "a".repeat(255)
        val tooLong = "a".repeat(256)

        assertTrue(form.copy(pickupLocation = longest, returnLocation = longest).errors(required = true).none)
        val errors = form.copy(pickupLocation = tooLong, returnLocation = tooLong).errors(required = true)

        assertEquals(FieldError.TooLong(255), errors.pickupLocation)
        assertEquals(FieldError.TooLong(255), errors.returnLocation)
    }

    @Test
    fun `een leeg nieuw formulier heeft geen fouten`() {
        assertTrue(RentalTermsForm().errors(required = false).none)
    }

    @Test
    fun `bij bestaande voorwaarden zijn prijs en ophaallocatie verplicht`() {
        val errors = RentalTermsForm().errors(required = true)

        assertEquals(FieldError.Required, errors.pricePerDay)
        assertEquals(FieldError.Required, errors.pickupLocation)
        assertNull(errors.returnLocation)
    }
}
