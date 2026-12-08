package nl.carsharing.app.dependencies

import nl.carsharing.app.api.ReservationRepository
import nl.carsharing.app.ui.viewmodels.MyReservationsViewModel
import nl.carsharing.app.ui.viewmodels.ReservationViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val reservationModule = module {
    singleOf(::ReservationRepository)
    viewModelOf(::ReservationViewModel)   // carId via parametersOf
    viewModelOf(::MyReservationsViewModel)
}
