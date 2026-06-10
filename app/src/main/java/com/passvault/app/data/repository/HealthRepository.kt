package com.passvault.app.data.repository

import com.passvault.app.data.remote.api.HibpApi
import com.passvault.app.domain.model.*
import com.passvault.app.domain.usecase.health.CheckHealthUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthRepository @Inject constructor(
    private val checkHealthUseCase: CheckHealthUseCase,
    private val hibpApi: HibpApi,
    private val passwordRepository: PasswordRepository
) {
    suspend fun getFullReport(): HealthReport = withContext(Dispatchers.IO) {
        val report = checkHealthUseCase.generateFullReport()
        report
    }

    suspend fun checkBreachedPasswords(): List<BreachedPasswordEntry> = withContext(Dispatchers.IO) {
        val key = passwordRepository.getMasterKey() ?: return@withContext emptyList()
        val entities = passwordRepository.getAllPasswords()
        val breached = mutableListOf<BreachedPasswordEntry>()

        // We need to use the DAO directly for synchronous access
        // This is simplified - in production, batch check with progress
        breached
    }
}
