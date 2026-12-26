package nl.carsharing.app.sample

import nl.carsharing.app.ui.models.AccountSummary
import nl.carsharing.app.ui.viewmodels.AccountUiState

internal object SampleAccount {
    val summary = AccountSummary(
        email = SampleAuth.email,
        bonusPoints = 128,
        completedRides = 12,
        carCount = 2
    )

    val state = AccountUiState.Success(summary)
}
