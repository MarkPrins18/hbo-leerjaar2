package nl.carsharing.app.dependencies

import nl.carsharing.app.api.AccountRepository
import nl.carsharing.app.ui.viewmodels.AccountViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val accountModule = module {
    singleOf(::AccountRepository)
    viewModelOf(::AccountViewModel)
}
