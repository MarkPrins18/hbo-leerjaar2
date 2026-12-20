package nl.carsharing.app.sample

import nl.carsharing.app.ui.models.AccountSummary
import nl.carsharing.app.ui.models.RegisterForm

internal object SampleAccount {
    val account = AccountSummary(
        email = "jan@voorbeeld.nl",
        bonusPoints = 128,
        completedRides = 12,
        carCount = 2
    )

    // Meets every rule of PasswordChecklist
    val password = "Geheim123!"

    // Misses only the special character, like the S05 wireframe
    val registerForm = RegisterForm(email = account.email, password = "Geheim123")

    val completeRegisterForm = registerForm.copy(password = password, repeatPassword = password)
}
