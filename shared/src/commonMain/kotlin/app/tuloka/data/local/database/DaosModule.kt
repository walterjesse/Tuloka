package app.tuloka.data.local.database

import org.koin.dsl.module

val daosModule = module {
    single { get<TulokaDatabase>().storageChannelDao() }
    single { get<TulokaDatabase>().fileDao() }
    single { get<TulokaDatabase>().folderDao() }
    single { get<TulokaDatabase>().transferDao() }
    single { get<TulokaDatabase>().backupDao() }
    single { get<TulokaDatabase>().exclusionDao() }
    single { get<TulokaDatabase>().thumbnailDao() }
    single { get<TulokaDatabase>().cacheDao() }
    single { get<TulokaDatabase>().pendingDeleteDao() }
    single { get<TulokaDatabase>().filePartDao() }
    single { get<TulokaDatabase>().proxyDao() }
    single { get<TulokaDatabase>().folderTombstoneDao() }
    single { get<TulokaDatabase>().playbackPositionDao() }
    single { get<TulokaDatabase>().lokaAccessDao() }
}
