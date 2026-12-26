import config.JWT_SECRET_MIN_LENGTH
import config.JwtConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// ==================== Test data ====================

private fun jwtConfig(secret: String) = JwtConfig(
    secret = secret,
    issuer = "carshare",
    audience = "carshare-users",
    realm = "carshare",
    expirationMinutes = 60
)

// ==================== 1. Validation: JWT secret ====================

class JwtConfigTest {

    @Test
    fun `secret of exactly 32 characters is allowed`() {
        val secret = "a".repeat(JWT_SECRET_MIN_LENGTH)

        assertEquals(secret, jwtConfig(secret).secret)
    }

    @Test
    fun `secret of 31 characters throws an error on startup`() {
        assertFailsWith<IllegalArgumentException> { jwtConfig("a".repeat(JWT_SECRET_MIN_LENGTH - 1)) }
    }

    @Test
    fun `missing secret throws an error on startup`() {
        assertFailsWith<IllegalArgumentException> { jwtConfig("") }
    }
}
