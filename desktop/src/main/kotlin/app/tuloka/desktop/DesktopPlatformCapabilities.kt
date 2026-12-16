package app.tuloka.desktop

import app.tuloka.desktop.network.DesktopNetworkMonitor
import app.tuloka.presentation.platform.PlatformCapabilities

class DesktopPlatformCapabilities(networkMonitor: DesktopNetworkMonitor) : PlatformCapabilities {

    override val supportsAutoBackup: Boolean = true

    override val supportsBackupConditions: Boolean = false

    override val supportsNotificationSettings: Boolean = false

    override val detectsMeteredNetworks: Boolean = networkMonitor.detectsMetered

    override val supportsBackgroundPlayback: Boolean = false

    override val supportsStartWithComputer: Boolean = true

    override val requiresPermissions: Boolean = false

    override val supportsPullToRefresh: Boolean = false

    override val supportsAppLock: Boolean = false

    override val supportsScreenCaptureBlocking: Boolean = false

    override val supportsDynamicColor: Boolean = false

    override val usesRemoteControl: Boolean = false

    override val usesPointerSelection: Boolean = true

    override val supportsSyncedFolder: Boolean = true

    override val supportsSharedLoka: Boolean = true
}
