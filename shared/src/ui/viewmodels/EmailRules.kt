package nl.carsharing.app.ui.viewmodels

/** The pattern of `validateEmail` in `server/src/services/CarValidation.kt`. */
private val EMAIL_PATTERN = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

fun isValidEmail(email: String): Boolean = EMAIL_PATTERN.matches(email.trim())
