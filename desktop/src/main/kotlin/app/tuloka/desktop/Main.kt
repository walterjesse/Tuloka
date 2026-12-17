package app.tuloka.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.key.Keyer
import coil3.request.Options
import coil3.request.crossfade
import app.tuloka.core.common.AppResult
import app.tuloka.core.files.AppStoragePaths
import app.tuloka.core.files.PendingShare
import app.tuloka.core.logging.DebugLogController
import app.tuloka.core.media.ThumbnailFetcherFactory
import app.tuloka.core.media.ThumbnailModel
import app.tuloka.core.media.ThumbnailStore
import app.tuloka.core.media.thumbnailCacheKey
import app.tuloka.core.publish.PublishScheduler
import app.tuloka.core.transfer.MaintenanceScheduler
import app.tuloka.core.update.UpdateNotices
import app.tuloka.data.local.database.DatabaseFileVersion
import app.tuloka.data.local.database.TULOKA_DATABASE_VERSION
import app.tuloka.data.repository.FolderOwnershipRepair
import app.tuloka.desktop.di.desktopModule
import app.tuloka.desktop.integration.WindowsExplorerMenu
import app.tuloka.desktop.resources.Res as DesktopRes
import app.tuloka.desktop.resources.app_already_running
import app.tuloka.desktop.resources.database_newer_version
import app.tuloka.desktop.resources.tray_back_up_now
import app.tuloka.desktop.resources.tray_open
import app.tuloka.desktop.resources.tray_quit
import app.tuloka.desktop.resources.tray_running_message
import app.tuloka.desktop.resources.tray_running_title
import app.tuloka.desktop.resources.tray_send_clipboard
import app.tuloka.desktop.resources.tray_send_to_drop
import app.tuloka.desktop.resources.tray_sync_folder
import app.tuloka.desktop.resources.drop_arrival_message
import app.tuloka.desktop.resources.drop_arrival_title
import app.tuloka.desktop.resources.drop_sent_message
import app.tuloka.desktop.resources.drop_sent_text_message
import app.tuloka.desktop.resources.drop_sent_title
import app.tuloka.desktop.resources.tray_update_message
import app.tuloka.desktop.resources.tray_update_title
import app.tuloka.desktop.startup.DesktopAutoStart
import app.tuloka.desktop.tray.DesktopBackgroundPolicy
import app.tuloka.desktop.tray.TrayHint
import app.tuloka.desktop.ui.FullscreenController
import app.tuloka.desktop.ui.LocalFullscreenController
import app.tuloka.desktop.ui.ProvideDesktopPlatformActions
import app.tuloka.desktop.ui.drawable
import app.tuloka.desktop.window.MIN_WINDOW_HEIGHT
import app.tuloka.desktop.window.MIN_WINDOW_WIDTH
import app.tuloka.desktop.window.WindowGeometry
import app.tuloka.desktop.window.WindowGeometryStore
import app.tuloka.desktop.window.WindowsFullscreen
import app.tuloka.desktop.window.WindowsTitleBar
import app.tuloka.domain.model.AppTheme
import app.tuloka.domain.model.BackupTrigger
import app.tuloka.domain.model.LauncherIcon
import app.tuloka.domain.repository.BackupRepository
import app.tuloka.domain.repository.DropRepository
import app.tuloka.domain.repository.SyncFolderRepository
import app.tuloka.domain.repository.FileRepository
import app.tuloka.domain.repository.SettingsRepository
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.domain.repository.TrashRepository
import app.tuloka.presentation.TulokaApp
import app.tuloka.presentation.theme.systemDarkTheme
import app.tuloka.resources.Res as SharedRes
import app.tuloka.resources.app_name
import com.sun.jna.Platform
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.GraphicsEnvironment
import java.awt.Frame
import java.awt.Taskbar
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import javax.swing.JOptionPane
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin
import app.tuloka.core.telegram.DesktopTelegramClient
import app.tuloka.core.telegram.RateProbe
import app.tuloka.core.telegram.TelegramClient
import app.tuloka.core.telegram.TelegramConnectionState
import app.tuloka.domain.repository.TelegramAuthRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val SYNC_INTERVAL_MS = 5 * 60_000L

private const val PROBE_READY_TIMEOUT_MS = 120_000L
private const val PROBE_TOTAL_TIMEOUT_MS = 240_000L

/** Runs the rate probe and formats its report; shared by the CLI path and the signal path. */
private suspend fun runRateProbeText(): String {
    // RateProbe is built here on purpose: DesktopTelegramClient is only bound as the
    // TelegramClient interface, so constructor-injecting the concrete type would fail.
    val client = runCatching { getKoin().get<TelegramClient>() }.getOrNull()
    val probe = (client as? DesktopTelegramClient)?.let { RateProbe(it) }
        ?: return "probe: desktop Telegram client unavailable"
    return runCatching { probe.run() }.fold(
        onSuccess = { report ->
            buildString {
                appendLine("Tuloka rate probe")
                appendLine("sent: ${report.sent} in ${report.elapsedMillis} ms")
                appendLine("observed: " + (report.perMinute?.let { String.format("%.0f", it) } ?: "?") + " messages/min")
                appendLine("flood wait: " + (report.floodSeconds?.let { "${it}s" } ?: "none"))
                appendLine("error: ${report.error ?: "none"}")
            }
        },
        onFailure = { "Tuloka rate probe failed: ${it.message}" }
    )
}

private fun writeProbeResult(text: String) {
    runCatching {
        java.io.File(getKoin().get<AppStoragePaths>().filesDir, "rate-probe-result.txt").writeText(text)
    }
}

/** Files passed by the Windows Explorer "Send with Tuloka" entry. */
private fun sendTargets(args: Array<String>): List<String> {
    val index = args.indexOfFirst { it == "--send" }
    if (index < 0) return emptyList()
    return args.drop(index + 1).filterNot { it.startsWith("--") }
}

fun main(args: Array<String>) {
    startKoin {
        modules(desktopModule)
    }
    val storagePaths = getKoin().get<AppStoragePaths>()
    val instanceSignal = InstanceSignal(storagePaths.filesDir)
    val sendTargets = sendTargets(args)
    if (!SingleInstanceLock(storagePaths.filesDir).acquire()) {
        if ("--rate-test" in args) instanceSignal.requestRateTest()
        val forwarded = sendTargets.isNotEmpty() && instanceSignal.requestSend(sendTargets)
        if (!forwarded && !instanceSignal.requestShow()) {
            JOptionPane.showMessageDialog(
                null,
                runBlocking { getString(DesktopRes.string.app_already_running) },
                runBlocking { getString(SharedRes.string.app_name) },
                JOptionPane.INFORMATION_MESSAGE
            )
        }
        exitProcess(0)
    }
    // A database written by a newer build cannot be opened by this one: Room would fail inside a
    // worker with an opaque IllegalStateException. Tell the user before anything touches the data.
    val databaseVersion = DatabaseFileVersion.read(File(storagePaths.filesDir, "tuloka.db"))
    if (DatabaseFileVersion.isNewerThanApp(databaseVersion)) {
        if ("--rate-test" in args) {
            writeProbeResult(
                "probe: database version $databaseVersion is newer than this build ($TULOKA_DATABASE_VERSION)"
            )
        } else {
            JOptionPane.showMessageDialog(
                null,
                runBlocking {
                    getString(
                        DesktopRes.string.database_newer_version,
                        databaseVersion ?: 0,
                        TULOKA_DATABASE_VERSION
                    )
                },
                runBlocking { getString(SharedRes.string.app_name) },
                JOptionPane.WARNING_MESSAGE
            )
        }
        exitProcess(0)
    }
    val settingsRepository = getKoin().get<SettingsRepository>()
    val startHidden = DesktopAutoStart.BACKGROUND_ARG in args && runBlocking {
        settingsRepository.preferences.first().let { it.onboardingComplete && it.autoBackupEnabled }
    }
    val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    if ("--rate-test" in args) {
        backgroundScope.launch {
            // Step markers let a hang be told apart from a crash when reading the file.
            try {
                writeProbeResult("probe: started, waiting for Telegram READY")
                val auth = getKoin().get<TelegramAuthRepository>()
                val ready = withTimeoutOrNull(PROBE_READY_TIMEOUT_MS) {
                    runCatching { auth.connectionState.first { it == TelegramConnectionState.READY } }
                        .isSuccess
                } ?: false
                writeProbeResult("probe: ready=$ready, probing")
                val text = withTimeoutOrNull(PROBE_TOTAL_TIMEOUT_MS) { runRateProbeText() }
                writeProbeResult(text ?: "probe: overall timeout after ${PROBE_TOTAL_TIMEOUT_MS}ms")
            } catch (e: Throwable) {
                e.printStackTrace()
                runCatching { writeProbeResult("probe: crashed: ${e::class.simpleName}: ${e.message}") }
            }
            exitProcess(0)
        }
    }
    getKoin().get<DebugLogController>().start(
        backgroundScope,
        alwaysVerbose = System.getenv("TULOKA_DEBUG") == "1"
    )
    backgroundScope.launch {
        runCatching { getKoin().get<TransferRepository>().recoverOrphanedTransfers() }
        runCatching { getKoin().get<FileRepository>().sweepImportOrphans() }
        runCatching { getKoin().get<FolderOwnershipRepair>().refileStrayFiles() }
        getKoin().get<PublishScheduler>().kick()
        runCatching { getKoin().get<TrashRepository>().repairTrashTree() }
        val prefs = settingsRepository.preferences.first()
        getKoin().get<MaintenanceScheduler>().scheduleAll(
            backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
            backupIntervalHours = prefs.backupIntervalHours,
            wifiOnly = prefs.backupWifiOnly,
            chargingOnly = prefs.backupChargingOnly,
            instantBackup = prefs.instantBackupEnabled,
            updateChecks = prefs.updateCheckEnabled
        )
    }
    val explorerMenu = WindowsExplorerMenu()
    settingsRepository.preferences
        .map { it.explorerMenuEnabled }
        .distinctUntilChanged()
        .onEach { enabled -> runCatching { explorerMenu.setEnabled(enabled) } }
        .launchIn(backgroundScope)
    val autoStart = getKoin().get<DesktopAutoStart>()
    settingsRepository.preferences
        .map { it.onboardingComplete && it.autoBackupEnabled && it.startWithComputer }
        .distinctUntilChanged()
        .onEach { autoStart.apply(it) }
        .launchIn(backgroundScope)
    val backgroundPolicy = getKoin().get<DesktopBackgroundPolicy>()
    val trayHint = TrayHint(storagePaths.filesDir)
    application {
        val geometryStore = remember { WindowGeometryStore(File(storagePaths.filesDir, WINDOW_GEOMETRY_FILE)) }
        val screens = remember {
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
                .map { it.defaultConfiguration.bounds }
        }
        val savedGeometry = remember { geometryStore.load(screens) }
        // AWT coordinates are already scaled user space, so they map 1:1 onto Compose's dp.
        val windowState = rememberWindowState(
            placement = if (savedGeometry?.maximized == true) {
                WindowPlacement.Maximized
            } else {
                WindowPlacement.Floating
            },
            position = savedGeometry
                ?.let { WindowPosition(it.x.dp, it.y.dp) }
                ?: WindowPosition.PlatformDefault,
            size = savedGeometry?.let { DpSize(it.width.dp, it.height.dp) }
                ?: DpSize(1200.dp, 800.dp)
        )
        val floatingBounds = remember {
            mutableStateOf(savedGeometry ?: WindowGeometry(x = 0, y = 0, width = 1200, height = 800))
        }
        LaunchedEffect(windowState) {
            snapshotFlow<WindowGeometry?> {
                if (windowState.placement == WindowPlacement.Floating) {
                    val x = windowState.position.x.value
                    val y = windowState.position.y.value
                    val width = windowState.size.width.value
                    val height = windowState.size.height.value
                    // PlatformDefault, and a window Windows has not placed yet, report NaN.
                    if (!x.isFinite() || !y.isFinite() || !width.isFinite() || !height.isFinite()) {
                        null
                    } else {
                        WindowGeometry(
                            x = x.roundToInt(),
                            y = y.roundToInt(),
                            width = width.roundToInt(),
                            height = height.roundToInt()
                        )
                    }
                } else {
                    floatingBounds.value.copy(
                        maximized = windowState.placement == WindowPlacement.Maximized
                    )
                }
            }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { geometry ->
                    if (windowState.placement == WindowPlacement.Floating) {
                        floatingBounds.value = geometry
                    }
                    delay(WINDOW_GEOMETRY_SAVE_DELAY_MS)
                    geometryStore.save(geometry)
                }
        }
        var windowVisible by remember { mutableStateOf(!startHidden) }
        var focusRequests by remember { mutableIntStateOf(0) }
        val keepRunning by remember { backgroundPolicy.keepRunning }
            .collectAsState(initial = null)
        val trayState = rememberTrayState()
        val showWindow: () -> Unit = {
            windowVisible = true
            windowState.isMinimized = false
            focusRequests += 1
        }
        LaunchedEffect(Unit) {
            if (sendTargets.isNotEmpty()) {
                backgroundScope.launch {
                    val report = runCatching {
                        getKoin().get<DropRepository>().send(sendTargets)
                    }.getOrNull()
                    if (report != null && report.total > 0) {
                        runCatching {
                            trayState.sendNotification(
                                Notification(
                                    getString(DesktopRes.string.drop_sent_title),
                                    getString(
                                        DesktopRes.string.drop_sent_message,
                                        report.total
                                    )
                                )
                            )
                        }
                    }
                }
            }
            instanceSignal.showRequests().collect { showWindow() }
        }
        LaunchedEffect(Unit) {
            instanceSignal.rateTestRequests().collect {
                runCatching {
                    val text = runRateProbeText()
                    writeProbeResult(text)
                    trayState.sendNotification(
                        Notification("Tuloka rate probe", text.lineSequence().first())
                    )
                }
            }
        }
        LaunchedEffect(Unit) {
            instanceSignal.sendRequests().collect { paths ->
                val report = runCatching {
                    getKoin().get<DropRepository>().send(paths)
                }.getOrNull()
                if (report != null && report.total > 0) {
                    runCatching {
                        trayState.sendNotification(
                            Notification(
                                getString(DesktopRes.string.drop_sent_title),
                                getString(DesktopRes.string.drop_sent_message, report.total)
                            )
                        )
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            // Keeps a synced folder current while the app runs, in or out of the tray.
            val syncFolder = getKoin().get<SyncFolderRepository>()
            while (true) {
                val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
                if (prefs != null && prefs.syncFolderEnabled) {
                    runCatching { syncFolder.runOnce() }
                }
                delay(SYNC_INTERVAL_MS)
            }
        }
        LaunchedEffect(Unit) {
            val dropRepository = getKoin().get<DropRepository>()
            val settings = getKoin().get<SettingsRepository>()
            var known = emptySet<String>()
            var firstPass = true
            while (true) {
                val arrivals = runCatching {
                    dropRepository.observeArrivals().first()
                }.getOrDefault(emptyList())
                // Files already waiting at launch stay quiet; only later arrivals notify.
                val fresh = if (firstPass) {
                    emptyList()
                } else {
                    arrivals.filterNot { it.id in known }
                }
                known = arrivals.mapTo(mutableSetOf()) { it.id }
                val prefs = runCatching { settings.preferences.first() }.getOrNull()
                if (prefs != null) {
                    val shouldFetch = arrivals.isNotEmpty() && (firstPass || fresh.isNotEmpty())
                    if (prefs.dropAutoDownload && shouldFetch) {
                        runCatching { dropRepository.autoDownloadArrivals() }
                    }
                    if (prefs.dropNotifications && fresh.isNotEmpty()) {
                        runCatching {
                            trayState.sendNotification(
                                Notification(
                                    getString(DesktopRes.string.drop_arrival_title),
                                    getString(
                                        DesktopRes.string.drop_arrival_message,
                                        fresh.size
                                    )
                                )
                            )
                        }
                    }
                }
                firstPass = false
                delay(30_000)
            }
        }
        LaunchedEffect(Unit) {
            getKoin().get<UpdateNotices>().found.collect { release ->
                if (!windowVisible) {
                    trayState.sendNotification(
                        Notification(
                            getString(DesktopRes.string.tray_update_title),
                            getString(
                                DesktopRes.string.tray_update_message,
                                getString(SharedRes.string.app_name),
                                release.version
                            )
                        )
                    )
                }
            }
        }
        LaunchedEffect(windowVisible, keepRunning) {
            if (!windowVisible && keepRunning == false) exitApplication()
        }
        val launcherIcon by remember {
            settingsRepository.preferences.map { it.launcherIcon }.distinctUntilChanged()
        }.collectAsState(initial = LauncherIcon.CLASSIC)
        val appIcon = painterResource(launcherIcon.drawable)
        LaunchedEffect(appIcon) {
            if (Taskbar.isTaskbarSupported() &&
                Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)
            ) {
                runCatching {
                    Taskbar.getTaskbar().iconImage =
                        appIcon.toAwtImage(Density(1f), LayoutDirection.Ltr, Size(512f, 512f))
                }
            }
        }
        val hintTitle = stringResource(DesktopRes.string.tray_running_title)
        val hintMessage = stringResource(DesktopRes.string.tray_running_message)
        if (keepRunning == true || !windowVisible) {
            Tray(
                icon = appIcon,
                state = trayState,
                tooltip = stringResource(SharedRes.string.app_name),
                onAction = showWindow,
                menu = {
                    Item(stringResource(DesktopRes.string.tray_open), onClick = showWindow)
                    Item(stringResource(DesktopRes.string.tray_send_to_drop), onClick = {
                        val dialog = FileDialog(
                            null as Frame?,
                            "Tuloka Drop",
                            FileDialog.LOAD
                        ).apply {
                            isMultipleMode = true
                            isVisible = true
                        }
                        val paths = dialog.files?.map { it.absolutePath }.orEmpty()
                        if (paths.isNotEmpty()) {
                            backgroundScope.launch {
                                val report = runCatching {
                                    getKoin().get<DropRepository>().send(paths)
                                }.getOrNull()
                                if (report != null && report.total > 0) {
                                    runCatching {
                                        trayState.sendNotification(
                                            Notification(
                                                getString(DesktopRes.string.drop_sent_title),
                                                getString(
                                                    DesktopRes.string.drop_sent_message,
                                                    report.total
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    })
                    Item(stringResource(DesktopRes.string.tray_send_clipboard), onClick = {
                        val text = runCatching {
                            Toolkit.getDefaultToolkit().systemClipboard
                                .getData(DataFlavor.stringFlavor) as? String
                        }.getOrNull()
                        if (!text.isNullOrBlank()) {
                            backgroundScope.launch {
                                val sent = runCatching {
                                    getKoin().get<DropRepository>().sendText(text, "Clipboard")
                                }.getOrNull()
                                if (sent is AppResult.Success) {
                                    runCatching {
                                        trayState.sendNotification(
                                            Notification(
                                                getString(DesktopRes.string.drop_sent_title),
                                                getString(
                                                    DesktopRes.string.drop_sent_text_message
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    })
                    Item(stringResource(DesktopRes.string.tray_sync_folder), onClick = {
                        backgroundScope.launch {
                            runCatching { getKoin().get<SyncFolderRepository>().runOnce() }
                        }
                    })
                    Item(stringResource(DesktopRes.string.tray_back_up_now), onClick = {
                        backgroundScope.launch {
                            getKoin().get<BackupRepository>().startBackup(BackupTrigger.MANUAL)
                        }
                    })
                    Separator()
                    Item(stringResource(DesktopRes.string.tray_quit), onClick = ::exitApplication)
                }
            )
        }
        Window(
            onCloseRequest = {
                if (keepRunning == true) {
                    windowVisible = false
                    if (trayHint.claimFirstTime()) {
                        trayState.sendNotification(Notification(hintTitle, hintMessage))
                    }
                } else {
                    exitApplication()
                }
            },
            visible = windowVisible,
            title = stringResource(SharedRes.string.app_name),
            icon = appIcon,
            state = windowState
        ) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH, MIN_WINDOW_HEIGHT)
            DisposableEffect(window) {
                val listener = object : DropTargetAdapter() {
                    override fun drop(event: DropTargetDropEvent) {
                        event.acceptDrop(DnDConstants.ACTION_COPY)
                        val paths = runCatching {
                            val transferable = event.transferable
                            if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                @Suppress("UNCHECKED_CAST")
                                val files = transferable.getTransferData(
                                    DataFlavor.javaFileListFlavor
                                ) as List<java.io.File>
                                files.map { it.absolutePath }
                            } else {
                                emptyList()
                            }
                        }.getOrDefault(emptyList())
                        event.dropComplete(paths.isNotEmpty())
                        if (paths.isNotEmpty()) {
                            backgroundScope.launch {
                                val report = runCatching {
                                    getKoin().get<DropRepository>().send(paths)
                                }.getOrNull()
                                if (report != null && report.total > 0) {
                                    runCatching {
                                        trayState.sendNotification(
                                            Notification(
                                                getString(DesktopRes.string.drop_sent_title),
                                                getString(
                                                    DesktopRes.string.drop_sent_message,
                                                    report.total
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                window.dropTarget = DropTarget(
                    window,
                    DnDConstants.ACTION_COPY,
                    listener,
                    true
                )
                onDispose { window.dropTarget = null }
            }
            val fullscreenController = remember(window) {
                if (Platform.isWindows()) {
                    val windowsFullscreen = WindowsFullscreen(window)
                    FullscreenController(
                        isFullscreen = { windowsFullscreen.isActive },
                        toggle = windowsFullscreen::toggle
                    )
                } else {
                    FullscreenController(
                        isFullscreen = { windowState.placement == WindowPlacement.Fullscreen },
                        toggle = {
                            windowState.placement =
                                if (windowState.placement == WindowPlacement.Fullscreen) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Fullscreen
                                }
                        }
                    )
                }
            }
            LaunchedEffect(focusRequests) {
                if (focusRequests > 0) window.toFront()
            }
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .components {
                        add(ThumbnailFetcherFactory(getKoin().get<ThumbnailStore>()))
                        add(Keyer<ThumbnailModel> { data, _: Options ->
                            thumbnailCacheKey(data.fileId)
                        })
                    }
                    .crossfade(true)
                    .build()
            }
            val theme by remember {
                settingsRepository.preferences.map { it.theme }.distinctUntilChanged()
            }.collectAsState(initial = AppTheme.SYSTEM)
            val systemDark = systemDarkTheme()
            val darkTitleBar = when (theme) {
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
                AppTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(darkTitleBar) { WindowsTitleBar.setDark(window, darkTitleBar) }
            CompositionLocalProvider(LocalFullscreenController provides fullscreenController) {
                ProvideDesktopPlatformActions {
                    TulokaApp(
                        pendingShare = getKoin().get<PendingShare>(),
                        notificationDestination = null,
                        onDestinationHandled = {}
                    )
                }
            }
        }
    }
}

private const val WINDOW_GEOMETRY_FILE = "window-geometry.txt"
private const val WINDOW_GEOMETRY_SAVE_DELAY_MS = 600L

/** The display scaling that turns dp into this screen's pixels, matching where the point lands. */

