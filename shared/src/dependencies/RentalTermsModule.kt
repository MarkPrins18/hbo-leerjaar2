package nl.carsharing.app.dependencies

import nl.carsharing.app.ui.viewmodels.RentalTermsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val rentalTermsModule = module {
    viewModelOf(::RentalTermsViewModel)
}
