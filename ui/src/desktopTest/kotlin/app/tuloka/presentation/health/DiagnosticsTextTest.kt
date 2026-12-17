package app.tuloka.presentation.health

import app.tuloka.core.telegram.TelegramConnectionState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTextTest {

    @Test
    fun `report includes version counts and no secrets`() {
        val state = HealthUiState(
            loading = false,
            connection = TelegramConnectionState.READY,
            totalFiles = 10,
            backedUpFiles = 8,
            queuedFiles = 1,
            localOnlyFiles = 0,
            failedFiles = 1,
            remoteBytes = 2048,
            activeTransfers = 2,
            failedTransfers = 1,
            duplicateGroups = 3,
            duplicateBytes = 512,
            lastBackupAt = 1_700_000_000_000
        )
        val report = DiagnosticsText.build("1.2.0", "Test OS 1.0 (x64)", "Connected", state, now = 0)
        assertTrue(report.contains("App version: 1.2.0"))
        assertTrue(report.contains("Files in Loka: 10"))
        assertTrue(report.contains("Transfers: 2 running, 1 failed"))
        assertFalse(report.contains("token"))
    }
}