package app.tuloka.presentation.di

import app.tuloka.presentation.AppViewModel
import app.tuloka.presentation.channels.ChannelsViewModel
import app.tuloka.presentation.collection.CollectionViewModel
import app.tuloka.presentation.duplicates.DuplicatesViewModel
import app.tuloka.presentation.files.FileClipboard
import app.tuloka.presentation.files.FilesViewModel
import app.tuloka.presentation.gallery.GalleryViewModel
import app.tuloka.presentation.health.HealthViewModel
import app.tuloka.presentation.home.HomeViewModel
import app.tuloka.presentation.lan.LanLaunchRequests
import app.tuloka.presentation.lan.LanViewModel
import app.tuloka.presentation.onboarding.OnboardingViewModel
import app.tuloka.presentation.note.NoteEditorViewModel
import app.tuloka.presentation.preview.PreviewContentResolver
import app.tuloka.presentation.preview.PreviewViewModel
import app.tuloka.presentation.proxy.ProxyViewModel
import app.tuloka.presentation.search.SearchViewModel
import app.tuloka.presentation.sharedloka.SharedLokaViewModel
import app.tuloka.presentation.settings.ExclusionsViewModel
import app.tuloka.presentation.settings.SettingsViewModel
import app.tuloka.presentation.transfers.TransfersViewModel
import app.tuloka.presentation.trash.TrashViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import app.tuloka.presentation.common.UserNotices

val sharedUiModule = module {
    singleOf(::PreviewContentResolver)
    singleOf(::FileClipboard)
    single { UserNotices() }
    single { LanLaunchRequests() }
    viewModelOf(::AppViewModel)
    viewModelOf(::PreviewViewModel)
    viewModelOf(::ChannelsViewModel)
    viewModelOf(::CollectionViewModel)
    viewModelOf(::FilesViewModel)
    viewModelOf(::GalleryViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::LanViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::NoteEditorViewModel)
    viewModelOf(::ProxyViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ExclusionsViewModel)
    viewModelOf(::TransfersViewModel)
    viewModelOf(::TrashViewModel)
    viewModelOf(::DuplicatesViewModel)
    viewModelOf(::HealthViewModel)
    viewModelOf(::SharedLokaViewModel)
}
