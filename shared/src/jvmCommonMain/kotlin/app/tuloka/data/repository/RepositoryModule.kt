package app.tuloka.data.repository

import app.tuloka.core.crypto.DriveKeys
import app.tuloka.core.telegram.TelegramSession
import app.tuloka.data.remote.telegram.ManifestCodec
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.CacheRepository
import app.tuloka.domain.repository.ChannelRepository
import app.tuloka.domain.repository.DropRepository
import app.tuloka.domain.repository.ExclusionRepository
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.KeyBackupRepository
import app.tuloka.domain.repository.LokaStateSync
import app.tuloka.domain.repository.PlaybackPositionRepository
import app.tuloka.domain.repository.ProxyRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.SharedLokaRepository
import app.tuloka.domain.repository.SyncFolderRepository
import app.tuloka.domain.repository.SyncRepository
import app.tuloka.domain.repository.TelegramAuthRepository
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.domain.repository.TrashRepository
import app.tuloka.core.files.MergedFolders
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val repositoryModule = module {
    singleOf(::DriveKeys)
    singleOf(::ManifestCodec)
    singleOf(::ActiveChannel)
    singleOf(::ChannelOwnership)
    singleOf(::FolderOwnershipRepair)
    singleOf(::FileManifestPublisher)
    singleOf(::FolderPathResolver)
    singleOf(::EmptyBackupFolders)
    singleOf(::MergedFolders)
    singleOf(::FolderMerger)
    singleOf(::IndexSnapshot)
    singleOf(::FolderStateSynchronizer)
    singleOf(::LokaStateSynchronizer) bind LokaStateSync::class
    singleOf(::SettingsRepositoryImpl) bind SettingsRepository::class
    singleOf(::FileRepositoryImpl) bind FileRepository::class
    singleOf(::DropRepositoryImpl) bind DropRepository::class
    singleOf(::SyncFolderRepositoryImpl) bind SyncFolderRepository::class
    singleOf(::TrashRepositoryImpl) bind TrashRepository::class
    singleOf(::TransferRepositoryImpl) bind TransferRepository::class
    singleOf(::BackupRepositoryImpl) bind BackupRepository::class
    singleOf(::ExclusionRepositoryImpl) bind ExclusionRepository::class
    singleOf(::TelegramAuthRepositoryImpl) bind TelegramAuthRepository::class
    singleOf(::TelegramSession)
    singleOf(::ProxyRepositoryImpl) bind ProxyRepository::class
    singleOf(::SyncRepositoryImpl) bind SyncRepository::class
    singleOf(::ChannelRepositoryImpl) bind ChannelRepository::class
    singleOf(::CacheRepositoryImpl) bind CacheRepository::class
    singleOf(::KeyBackupRepositoryImpl) bind KeyBackupRepository::class
    singleOf(::SharedLokaRepositoryImpl) bind SharedLokaRepository::class
    singleOf(::PlaybackPositionRepositoryImpl) bind PlaybackPositionRepository::class
}
