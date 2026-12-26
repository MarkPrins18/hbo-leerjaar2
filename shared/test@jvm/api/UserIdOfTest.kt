package nl.carsharing.app.api

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserIdOfTest {
    // Like a JWT: base64url without padding
    private fun jwt(payload: String) =
        "header." + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(payload.encodeToByteArray()) + ".signature"

    @Test
    fun `leest het gebruikers-id uit de JWT, bij elke lengte van de inhoud`() {
        assertEquals(7, userIdOf(jwt("""{"sub":"7"}""")))
        assertEquals(42, userIdOf(jwt("""{"sub":"42"}""")))
        assertEquals(123, userIdOf(jwt("""{"iss":"x","sub":"123","email":"a?>~@b.nl"}""")))
    }

    @Test
    fun `zonder bruikbaar id is het resultaat null`() {
        assertNull(userIdOf(jwt("""{"iss":"x"}""")))
        assertNull(userIdOf(jwt("""{"sub":"abc"}""")))
    }
}
