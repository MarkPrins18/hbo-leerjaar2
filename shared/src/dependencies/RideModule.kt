package nl.carsharing.app.dependencies

import nl.carsharing.app.api.RideRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val rideModule = module {
    singleOf(::RideRepository)
}
