/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.EntryPoints
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Registers this installation and refreshes the inbox and the release list. Nothing is installed here. */
class ControlSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun repository(): ControlRepository
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repository = EntryPoints.get(applicationContext, Deps::class.java).repository()
        if (!repository.enabled.first()) return@withContext Result.success()
        val token = runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }.getOrNull()
        // A missing token or a failed registration is a reason to try again later, not a crash.
        val registered = token != null && repository.registerDevice(token)
        when (repository.refreshDetailed()) {
            ControlRepository.RefreshOutcome.Success ->
                if (token == null || registered) Result.success() else Result.retry()
            ControlRepository.RefreshOutcome.Busy -> Result.success()
            is ControlRepository.RefreshOutcome.Failure -> Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "revibe_control_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ControlSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
