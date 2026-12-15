package app.tuloka.core.security

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val securityModule = module {
    singleOf(::AppLockManager)
}
