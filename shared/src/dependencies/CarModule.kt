package nl.carsharing.app.dependencies

import nl.carsharing.app.api.CarRepository
import nl.carsharing.app.db.LastSearchRepository
import nl.carsharing.app.ui.viewmodels.AddCarViewModel
import nl.carsharing.app.ui.viewmodels.CarCostViewModel
import nl.carsharing.app.ui.viewmodels.CarDetailViewModel
import nl.carsharing.app.ui.viewmodels.EditCarViewModel
import nl.carsharing.app.ui.viewmodels.HomeViewModel
import nl.carsharing.app.ui.viewmodels.MyCarsViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val carModule = module {
    singleOf(::CarRepository)
    singleOf(::LastSearchRepository)
    viewModelOf(::HomeViewModel)
    viewModelOf(::CarDetailViewModel)
    viewModelOf(::MyCarsViewModel)
    viewModelOf(::AddCarViewModel)
    viewModelOf(::EditCarViewModel)
    viewModelOf(::CarCostViewModel)
}
