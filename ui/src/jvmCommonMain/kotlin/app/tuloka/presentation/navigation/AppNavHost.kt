package app.tuloka.presentation.navigation

import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.compose.resources.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.tuloka.resources.Res
import app.tuloka.resources.album_not_in_folder
import app.tuloka.resources.collection_favorites_title
import app.tuloka.presentation.channels.ChannelsScreen
import app.tuloka.presentation.collection.CollectionScreen
import app.tuloka.presentation.duplicates.DuplicatesScreen
import app.tuloka.presentation.health.HealthScreen
import app.tuloka.presentation.sharedloka.SharedLokaScreen
import app.tuloka.presentation.files.FilesScreen
import app.tuloka.presentation.gallery.GalleryScreen
import app.tuloka.presentation.home.HomeScreen
import app.tuloka.presentation.navigateTopLevel
import app.tuloka.presentation.platform.LocalPlatformScreens
import app.tuloka.presentation.navigation.NavigationTransitions.isPeerSwitch
import app.tuloka.presentation.navigation.NavigationTransitions.movesForward
import app.tuloka.presentation.note.NoteEditorScreen
import app.tuloka.presentation.onboarding.OnboardingScreen
import app.tuloka.presentation.search.SearchScreen
import app.tuloka.presentation.proxy.ProxyScreen
import app.tuloka.presentation.settings.ExclusionsScreen
import app.tuloka.presentation.settings.SettingsScreen
import app.tuloka.presentation.settings.SettingsSectionScreen
import app.tuloka.presentation.settings.SettingsSectionType
import app.tuloka.presentation.transfers.TransfersScreen
import app.tuloka.presentation.trash.TrashScreen
import app.tuloka.presentation.navigation.components.UnderBottomBar

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: Route,
    tabSwitch: TabSwitch,
    modifier: Modifier = Modifier,
    verticalTabMotion: Boolean = false
) {
    val currentEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(currentEntry) { tabSwitch.end() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            val tab = tabSwitch.forward
            when {
                tab != null -> tabEnterFor(verticalTabMotion, tab, rtl)
                isPeerSwitch() -> tabEnterFor(verticalTabMotion, movesForward(), rtl)
                else -> NavigationTransitions.sharedAxisEnter(forward = true, rtl = rtl)
            }
        },
        exitTransition = {
            val tab = tabSwitch.forward
            when {
                tab != null -> tabExitFor(verticalTabMotion, tab, rtl)
                isPeerSwitch() -> tabExitFor(verticalTabMotion, movesForward(), rtl)
                else -> NavigationTransitions.sharedAxisExit(forward = true, rtl = rtl)
            }
        },
        popEnterTransition = {
            val tab = tabSwitch.forward
            when {
                tab != null -> tabEnterFor(verticalTabMotion, tab, rtl)
                isPeerSwitch() -> tabEnterFor(verticalTabMotion, movesForward(), rtl)
                else -> NavigationTransitions.sharedAxisEnter(forward = false, rtl = rtl)
            }
        },
        popExitTransition = {
            val tab = tabSwitch.forward
            when {
                tab != null -> tabExitFor(verticalTabMotion, tab, rtl)
                isPeerSwitch() -> tabExitFor(verticalTabMotion, movesForward(), rtl)
                else -> NavigationTransitions.sharedAxisExit(forward = false, rtl = rtl)
            }
        }
    ) {
        composable<Route.Onboarding> {
            OnboardingScreen(
                onOpenProxy = { navController.navigateOnce(Route.Proxy) },
                onFinished = {
                    navController.navigateOnce(Route.Home) {
                        popUpTo(Route.Onboarding) { inclusive = true }
                    }
                }
            )
        }
        composable<Route.Home> {
            UnderBottomBar {
                HomeScreen(
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenTransfers = { navController.navigateOnce(Route.Transfers) },
                    onOpenTrash = { navController.navigateOnce(Route.Trash) },
                    onOpenChannels = { navController.navigateOnce(Route.Channels) },
                    onOpenCollection = { navController.navigateOnce(Route.Collection(it.name)) },
                    onOpenAllFiles = {
                        navigateTopLevel(
                            navController,
                            tabSwitch,
                            TopLevelDestination.HOME.ordinal,
                            TopLevelDestination.FILES
                        )
                    },
                    onOpenCategory = { navController.navigateOnce(Route.Search(it.name)) },
                    onOpenBackupSettings = {
                        navController.navigateOnce(
                            Route.SettingsSection(SettingsSectionType.BACKUP.name)
                        )
                    },
                    onOpenSecuritySettings = {
                        navController.navigateOnce(
                            Route.SettingsSection(SettingsSectionType.SECURITY.name)
                        )
                    }
                )
            }
        }
        composable<Route.Files> { entry ->
            UnderBottomBar {
                val filesRoute = entry.toRoute<Route.Files>()
                val isRoot = filesRoute.folderId == null
                FilesScreen(
                    focusFileId = filesRoute.focusFileId,
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenCrumb = { folderId ->
                        val route = Route.Files(folderId)
                        if (!navController.popBackStack(route, inclusive = false)) {
                            navController.navigateOnce(route)
                        }
                    },
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenSearch = { folderId -> navController.navigateOnce(Route.Search(folderId = folderId)) },
                    onNewNote = { folderId ->
                        navController.navigateOnce(Route.NoteEditor(folderId = folderId))
                    },
                    onEditNote = { fileId, title ->
                        navController.navigateOnce(
                            Route.NoteEditor(fileId = fileId, title = title)
                        )
                    },
                    onBack = if (isRoot) null else ({ navController.popBackStackOnce() }),
                    onReplaceFolder = { survivorId ->
                        navController.navigate(Route.Files(survivorId)) {
                            popUpTo(filesRoute) { inclusive = true }
                        }
                    }
                )
            }
        }
        composable<Route.Gallery> {
            UnderBottomBar {
                val unfiledAlbumName = stringResource(Res.string.album_not_in_folder)
                val favoritesAlbumName = stringResource(Res.string.collection_favorites_title)
                GalleryScreen(
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenAlbum = { album ->
                        navController.navigateOnce(
                            Route.GalleryAlbum(
                                folderId = album.folderId,
                                title = if (album.favorites) favoritesAlbumName else album.name ?: unfiledAlbumName,
                                favorites = album.favorites
                            )
                        )
                    },
                    onOpenFolder = { folderId, fileId ->
                        navController.navigateOnce(Route.Files(folderId, fileId))
                    }
                )
            }
        }
        composable<Route.GalleryAlbum> {
            UnderBottomBar {
                GalleryScreen(
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenFolder = { folderId, fileId ->
                        navController.navigateOnce(Route.Files(folderId, fileId))
                    },
                    onBack = { navController.popBackStackOnce() }
                )
            }
        }
        composable<Route.Preview>(
            enterTransition = { NavigationTransitions.previewEnter() },
            exitTransition = { NavigationTransitions.fadeThroughExit() },
            popEnterTransition = { NavigationTransitions.fadeThroughEnter() },
            popExitTransition = { NavigationTransitions.previewExit() }
        ) {
            LocalPlatformScreens.current.Preview(
                onBack = { navController.popBackStackOnce() },
                onEditNote = { fileId, title ->
                    navController.navigateOnce(
                        Route.NoteEditor(fileId = fileId, title = title)
                    )
                }
            )
        }
        composable<Route.Transfers> {
            TransfersScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Search> {
            SearchScreen(
                onBack = { navController.popBackStackOnce() },
                onOpenFile = { id, sequence ->
                    navController.navigateOnce(sequence.routeFor(id))
                },
                onOpenFolder = { folderId, fileId ->
                    navController.navigateOnce(Route.Files(folderId, fileId))
                }
            )
        }
        composable<Route.Collection> {
            CollectionScreen(
                onBack = { navController.popBackStackOnce() },
                onOpenFile = { id, sequence ->
                    navController.navigateOnce(sequence.routeFor(id))
                },
                onOpenFolder = { navController.navigateOnce(Route.Files(it)) }
            )
        }
        composable<Route.NoteEditor> {
            NoteEditorScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Channels> {
            ChannelsScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Trash> {
            TrashScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Duplicates> {
            DuplicatesScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Health> {
            HealthScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.SharedLoka> {
            SharedLokaScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Settings> {
            UnderBottomBar {
                SettingsScreen(
                    onBack = null,
                    onOpenSection = { section ->
                        navController.navigateOnce(Route.SettingsSection(section.name))
                    }
                )
            }
        }
        composable<Route.SettingsSection> { entry ->
            val route = entry.toRoute<Route.SettingsSection>()
            val section = SettingsSectionType.entries
                .firstOrNull { it.name == route.section }
                ?: SettingsSectionType.ACCOUNT
            SettingsSectionScreen(
                section = section,
                onOpenChannels = { navController.navigateOnce(Route.Channels) },
                onBack = { navController.popBackStackOnce() },
                onOpenExclusions = { navController.navigateOnce(Route.Exclusions) },
                onOpenProxy = { navController.navigateOnce(Route.Proxy) },
                onOpenDuplicates = { navController.navigateOnce(Route.Duplicates) },
                onOpenHealth = { navController.navigateOnce(Route.Health) },
                onOpenSharedLoka = { navController.navigateOnce(Route.SharedLoka) },
                onLoggedOut = {
                    navController.navigateOnce(Route.Onboarding) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        composable<Route.Exclusions> {
            ExclusionsScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Proxy> {
            ProxyScreen(onBack = { navController.popBackStackOnce() })
        }
    }
}

private fun tabEnterFor(vertical: Boolean, forward: Boolean, rtl: Boolean) =
    if (vertical) NavigationTransitions.tabEnterVertical(forward)
    else NavigationTransitions.tabEnter(forward, rtl)

private fun tabExitFor(vertical: Boolean, forward: Boolean, rtl: Boolean) =
    if (vertical) NavigationTransitions.tabExitVertical(forward)
    else NavigationTransitions.tabExit(forward, rtl)
