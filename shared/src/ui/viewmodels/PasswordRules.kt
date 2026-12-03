package nl.carsharing.app.ui.viewmodels

const val PASSWORD_MIN_LENGTH = 8

/** BCrypt on the server ignores everything after the first 72 bytes, so the server rejects longer passwords. */
const val PASSWORD_MAX_BYTES = 72

/** The password rules of `validatePassword` in `server/src/services/CarValidation.kt`. */
enum class PasswordRequirement(val isMetBy: (String) -> Boolean) {
    MinLength({ it.length >= PASSWORD_MIN_LENGTH }),
    Uppercase({ password -> password.any { it.isUpperCase() } }),
    Lowercase({ password -> password.any { it.isLowerCase() } }),
    Digit({ password -> password.any { it.isDigit() } }),
    SpecialCharacter({ password -> password.any { !it.isLetterOrDigit() } })
}

fun isPasswordTooLong(password: String): Boolean = password.encodeToByteArray().size > PASSWORD_MAX_BYTES

fun isValidPassword(password: String): Boolean =
    PasswordRequirement.entries.all { it.isMetBy(password) } && !isPasswordTooLong(password)

fun passwordsMatch(password: String, repeatedPassword: String): Boolean =
    password.isNotEmpty() && password == repeatedPassword
