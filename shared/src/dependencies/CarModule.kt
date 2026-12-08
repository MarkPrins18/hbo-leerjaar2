package nl.carsharing.app.dependencies

import nl.carsharing.app.api.CarRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val carModule = module {
    singleOf(::CarRepository)
}
