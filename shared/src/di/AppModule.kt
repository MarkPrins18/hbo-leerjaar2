package nl.carsharing.app.di

import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.api.KtorAuthRepository
import nl.carsharing.app.api.Session
import nl.carsharing.app.api.createApiClient
import nl.carsharing.app.ui.screens.LoginViewModel
import nl.carsharing.app.ui.screens.RegisterViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val dataModule = module {
    single { createApiClient() }
    single { Session() }
    single<AuthRepository> { KtorAuthRepository(get()) }
}

val viewModelModule = module {
    viewModel { LoginViewModel(get(), get()) }
    viewModel { RegisterViewModel(get(), get()) }
}

val appModules = listOf(dataModule, viewModelModule)
