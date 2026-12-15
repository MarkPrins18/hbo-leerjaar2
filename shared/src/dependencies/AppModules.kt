package nl.carsharing.app.dependencies

import nl.carsharing.app.api.Session
import nl.carsharing.app.api.createApiClient
import nl.carsharing.app.data.AppSettingsRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val coreModule = module {
    single { createApiClient(get()) }
    singleOf(::Session)
    singleOf(::AppSettingsRepository)
}

val appModules = listOf(coreModule, authModule, carModule, reservationModule, rideModule, accountModule, rentalTermsModule)
