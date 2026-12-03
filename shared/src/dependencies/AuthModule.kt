package nl.carsharing.app.dependencies

import nl.carsharing.app.api.AuthRepository
import nl.carsharing.app.ui.viewmodels.LoginViewModel
import nl.carsharing.app.ui.viewmodels.RegisterViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val authModule = module {
    singleOf(::AuthRepository)
    viewModelOf(::LoginViewModel)
    viewModelOf(::RegisterViewModel)
}
