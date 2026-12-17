package app.tuloka.data.local.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import app.tuloka.data.local.dao.BackupDao
import app.tuloka.data.local.dao.CacheDao
import app.tuloka.data.local.dao.ExclusionDao
import app.tuloka.data.local.dao.LokaAccessDao
import app.tuloka.data.local.dao.FileDao
import app.tuloka.data.local.dao.FilePartDao
import app.tuloka.data.local.dao.ProxyDao
import app.tuloka.data.local.dao.FolderDao
import app.tuloka.data.local.dao.FolderTombstoneDao
import app.tuloka.data.local.dao.PendingDeleteDao
import app.tuloka.data.local.dao.PlaybackPositionDao
import app.tuloka.data.local.dao.StorageChannelDao
import app.tuloka.data.local.dao.ThumbnailDao
import app.tuloka.data.local.dao.TransferDao
import app.tuloka.data.local.entity.BackupRecordEntity
import app.tuloka.data.local.entity.BackupSessionEntity
import app.tuloka.data.local.entity.CacheEntryEntity
import app.tuloka.data.local.entity.ExclusionEntity
import app.tuloka.data.local.entity.FileEntity
import app.tuloka.data.local.entity.FilePartEntity
import app.tuloka.data.local.entity.ProxyEntity
import app.tuloka.data.local.entity.FolderEntity
import app.tuloka.data.local.entity.FolderTombstoneEntity
import app.tuloka.data.local.entity.LokaAclMetaEntity
import app.tuloka.data.local.entity.LokaFolderAccessEntity
import app.tuloka.data.local.entity.LokaMemberEntity
import app.tuloka.data.local.entity.LokaPermissionEntity
import app.tuloka.data.local.entity.PendingDeleteEntity
import app.tuloka.data.local.entity.PlaybackPositionEntity
import app.tuloka.data.local.entity.StorageChannelEntity
import app.tuloka.data.local.entity.ThumbnailEntity
import app.tuloka.data.local.entity.TransferEntity

@Database(
    entities = [
        FileEntity::class,
        FolderEntity::class,
        TransferEntity::class,
        BackupSessionEntity::class,
        BackupRecordEntity::class,
        ExclusionEntity::class,
        ThumbnailEntity::class,
        CacheEntryEntity::class,
        StorageChannelEntity::class,
        PendingDeleteEntity::class,
        FilePartEntity::class,
        ProxyEntity::class,
        FolderTombstoneEntity::class,
        PlaybackPositionEntity::class,
        LokaMemberEntity::class,
        LokaPermissionEntity::class,
        LokaFolderAccessEntity::class,
        LokaAclMetaEntity::class
    ],
    version = TULOKA_DATABASE_VERSION,
    exportSchema = true
)
@ConstructedBy(TulokaDatabaseConstructor::class)
abstract class TulokaDatabase : RoomDatabase() {
    abstract fun fileDao(): FileDao
    abstract fun folderDao(): FolderDao
    abstract fun transferDao(): TransferDao
    abstract fun backupDao(): BackupDao
    abstract fun exclusionDao(): ExclusionDao
    abstract fun thumbnailDao(): ThumbnailDao
    abstract fun cacheDao(): CacheDao
    abstract fun storageChannelDao(): StorageChannelDao
    abstract fun pendingDeleteDao(): PendingDeleteDao
    abstract fun filePartDao(): FilePartDao
    abstract fun proxyDao(): ProxyDao
    abstract fun folderTombstoneDao(): FolderTombstoneDao
    abstract fun playbackPositionDao(): PlaybackPositionDao
    abstract fun lokaAccessDao(): LokaAccessDao

    companion object {
        const val NAME = "tuloka.db"
    }
}
