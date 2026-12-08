package nl.carsharing.app.dependencies

import nl.carsharing.app.api.Session
import nl.carsharing.app.api.createApiClient
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val coreModule = module {
    single { createApiClient(get()) }
    singleOf(::Session)
}

val appModules = listOf(coreModule, authModule, carModule, rideModule, accountModule, rentalTermsModule)
