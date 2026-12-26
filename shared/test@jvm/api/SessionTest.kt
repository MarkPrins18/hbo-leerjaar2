package nl.carsharing.app.api

import com.russhwolf.settings.Settings
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionTest {
    private val settings = FakeSettings()

    private fun jwt(userId: Int): String {
        val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode("{\"sub\":\"$userId\"}".encodeToByteArray())
        return "header.$payload.signature"
    }

    @Test
    fun `saved token is restored by a new session`() {
        Session(settings).save(jwt(7))

        val restored = Session(settings)

        assertEquals(jwt(7), restored.token.value)
        assertEquals(7, restored.userId)
    }

    @Test
    fun `logging out and an expired session both remove the stored token`() {
        val session = Session(settings)

        session.save(jwt(7))
        session.clear()
        assertNull(Session(settings).token.value)

        session.save(jwt(7))
        session.expire()
        assertNull(Session(settings).token.value)
        assertEquals(7, session.expiredUserId)
    }

    @Test
    fun `unreadable stored token counts as not logged in`() {
        listOf("nonsense", "a.!!!.c", "a.bm90IGpzb24.c").forEach {
            settings.putString("TOKEN", it)

            assertNull(Session(settings).token.value)
        }
    }
}

// In memory; only the strings Session uses
private class FakeSettings : Settings {
    private val values = mutableMapOf<String, String>()

    override val keys: Set<String> get() = values.keys
    override val size: Int get() = values.size
    override fun clear() = values.clear()
    override fun remove(key: String) {
        values.remove(key)
    }

    override fun hasKey(key: String): Boolean = key in values
    override fun putString(key: String, value: String) {
        values[key] = value
    }

    override fun getString(key: String, defaultValue: String): String = values[key] ?: defaultValue
    override fun getStringOrNull(key: String): String? = values[key]

    override fun putInt(key: String, value: Int) = TODO()
    override fun getInt(key: String, defaultValue: Int): Int = TODO()
    override fun getIntOrNull(key: String): Int? = TODO()
    override fun putLong(key: String, value: Long) = TODO()
    override fun getLong(key: String, defaultValue: Long): Long = TODO()
    override fun getLongOrNull(key: String): Long? = TODO()
    override fun putFloat(key: String, value: Float) = TODO()
    override fun getFloat(key: String, defaultValue: Float): Float = TODO()
    override fun getFloatOrNull(key: String): Float? = TODO()
    override fun putDouble(key: String, value: Double) = TODO()
    override fun getDouble(key: String, defaultValue: Double): Double = TODO()
    override fun getDoubleOrNull(key: String): Double? = TODO()
    override fun putBoolean(key: String, value: Boolean) = TODO()
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = TODO()
    override fun getBooleanOrNull(key: String): Boolean? = TODO()
}
