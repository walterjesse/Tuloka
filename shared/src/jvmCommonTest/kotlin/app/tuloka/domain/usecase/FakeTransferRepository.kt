package app.tuloka.domain.usecase

import app.tuloka.core.common.AppResult
import app.tuloka.domain.repository.TransferRepository
import app.tuloka.testing.unused

internal class FakeTransferRepository : TransferRepository by unused() {
    val downloads = mutableListOf<String>()

    override suspend fun enqueueDownload(fileId: String, priority: Int): AppResult<String> {
        downloads += fileId
        return AppResult.Success(fileId)
    }
}
