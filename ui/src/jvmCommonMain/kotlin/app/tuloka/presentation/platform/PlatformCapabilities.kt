package app.tuloka.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

interface PlatformCapabilities {

    val supportsAutoBackup: Boolean

    val supportsBackupConditions: Boolean

    val supportsNotificationSettings: Boolean

    val detectsMeteredNetworks: Boolean

    val supportsBackgroundPlayback: Boolean

    val supportsStartWithComputer: Boolean

    val requiresPermissions: Boolean

    val supportsPullToRefresh: Boolean

    val supportsAppLock: Boolean

    val supportsScreenCaptureBlocking: Boolean

    val supportsDynamicColor: Boolean

    val usesPointerSelection: Boolean

    val usesRemoteControl: Boolean

    /** Two-way folder mirroring needs real filesystem paths, so it is desktop only. */
    val supportsSyncedFolder: Boolean

    /** Shared Lokas list the Loka's Telegram group; the Android client cannot yet. */
    val supportsSharedLoka: Boolean
}

val LocalPlatformCapabilities = staticCompositionLocalOf<PlatformCapabilities> {
    error("PlatformCapabilities is not provided")
}
