package nl.carsharing.app.dependencies

import nl.carsharing.app.api.RideRepository
import nl.carsharing.app.ui.viewmodels.ActiveRideViewModel
import nl.carsharing.app.ui.viewmodels.RideHistoryViewModel
import nl.carsharing.app.ui.viewmodels.RideTracker
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val rideModule = module {
    singleOf(::RideRepository)
    singleOf(::RideTracker)
    viewModelOf(::ActiveRideViewModel)
    viewModelOf(::RideHistoryViewModel)
}
