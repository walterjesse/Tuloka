package app.tuloka.di

import app.tuloka.core.common.commonModule
import app.tuloka.core.crypto.cryptoModule
import app.tuloka.core.dispatchers.dispatchersModule
import app.tuloka.core.files.filesModule
import app.tuloka.core.files.sharedFilesModule
import app.tuloka.core.logging.debugLogModule
import app.tuloka.core.media.mediaModule
import app.tuloka.core.network.networkModule
import app.tuloka.core.power.powerModule
import app.tuloka.core.permissions.permissionsModule
import app.tuloka.core.proxy.proxyModule
import app.tuloka.core.publish.publishModule
import app.tuloka.core.security.securityModule
import app.tuloka.core.telegram.telegramModule
import app.tuloka.core.transfer.transferEngineModule
import app.tuloka.core.transfer.transferModule
import app.tuloka.core.update.updateModule
import app.tuloka.data.local.database.daosModule
import app.tuloka.data.local.database.databaseModule
import app.tuloka.data.local.preferences.preferencesModule
import app.tuloka.data.repository.localDataModule
import app.tuloka.data.repository.repositoryModule
import app.tuloka.domain.usecase.useCaseModule
import app.tuloka.presentation.presentationModule

val appModules = listOf(
    commonModule,
    cryptoModule,
    dispatchersModule,
    filesModule,
    mediaModule,
    networkModule,
    powerModule,
    permissionsModule,
    proxyModule,
    publishModule,
    securityModule,
    telegramModule,
    transferModule,
    updateModule,
    databaseModule,
    daosModule,
    preferencesModule,
    repositoryModule,
    localDataModule,
    sharedFilesModule,
    debugLogModule,
    transferEngineModule,
    useCaseModule,
    presentationModule,
    lanModule
)
