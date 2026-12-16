package app.tuloka.core.transfer

import app.tuloka.core.media.LocalStreamServer
import app.tuloka.core.media.MediaSourceFactory
import app.tuloka.core.media.StreamedFrameSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val transferEngineModule = module {
    singleOf(::PreviewUploader)
    singleOf(::PartUploader)
    singleOf(::PartDownloader)
    single { UploadVerifier(get(), get(), get()) }
    singleOf(::DamagedUploads)
    singleOf(::LocalStreamServer)
    singleOf(::MediaSourceFactory)
    singleOf(::StreamedFrameSource)
    singleOf(::MissingSourceCleaner)
    singleOf(::TransferExecutor) bind TransferRunner::class
    singleOf(::TransferQueueDrainer)
}
