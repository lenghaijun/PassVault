package com.passvault.app.domain.usecase.sync

import com.passvault.app.data.repository.SyncRepository
import com.passvault.app.data.repository.SyncResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncUseCase @Inject constructor(
    private val syncRepository: SyncRepository
) {
    suspend fun pushToCloud(): SyncResult {
        return syncRepository.sync()
    }

    suspend fun pullFromCloud(syncPassword: CharArray): SyncResult {
        return syncRepository.pullFromCloud(syncPassword)
    }
}
