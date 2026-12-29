/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dd3boh.outertune.BuildConfig
import com.dd3boh.outertune.control.ControlApi.ControlResult
import com.dd3boh.outertune.control.ControlModels.Notification
import com.dd3boh.outertune.control.ControlModels.Release
import com.dd3boh.outertune.utils.dataStore
import com.dd3boh.outertune.utils.get
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One place for ReVibe Control state. Own keys, own cache and own notification list: nothing here
 * shares legacy update settings or the InterTune gate.
 */
@Singleton
class ControlRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ControlApi,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store get() = context.dataStore

    private val _notifications = MutableStateFlow(readNotifications())
    val notifications: StateFlow<List<Notification>> = _notifications.asStateFlow()

    private val _releases = MutableStateFlow(ControlModels.parseReleases(store[RELEASES_CACHE]).releases)
    val releases: StateFlow<List<Release>> = _releases.asStateFlow()

    private val _latest = MutableStateFlow(ControlModels.parseLatest(store[LATEST_CACHE]))
    val latest: StateFlow<Release?> = _latest.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Local preference: a person can turn ReVibe Control's notifications off without touching FCM. */
    val enabled = store.data.map { it[ENABLED_KEY] ?: true }

    /** Synchronous mirror for the one-time permission ask at app start. */
    fun enabledNow(): Boolean = store[ENABLED_KEY] ?: true

    suspend fun setEnabled(value: Boolean) {
        store.edit { it[ENABLED_KEY] = value }
    }

    sealed interface RefreshOutcome {
        data object Success : RefreshOutcome
        data object Busy : RefreshOutcome
        data class Failure(val reason: String) : RefreshOutcome
    }

    /** Kept for the settings screen; the worker uses [refreshDetailed] so a busy run is not retried. */
    suspend fun refresh(): Boolean = refreshDetailed() is RefreshOutcome.Success

    /** Fetches all three read endpoints. A failure is reported, never papered over with fake data. */
    suspend fun refreshDetailed(): RefreshOutcome {
        if (_refreshing.value) return RefreshOutcome.Busy
        _refreshing.value = true
        _error.value = null
        val errors = mutableListOf<String>()
        try {
            when (val answer = api.notifications()) {
                is ControlResult.Ok -> {
                    // Server order is newest first. Folding the reversed page keeps that order, and
                    // ControlPolicy still removes a push that the server also reported with an id.
                    val merged = answer.value.notifications.asReversed()
                        .fold(emptyList<ControlModels.Notification>()) { acc, incoming ->
                            ControlPolicy.addNotification(acc, incoming)
                        }
                        .toMutableList()
                    _notifications.value.forEach { local ->
                        if (merged.none { ControlPolicy.isSameMessage(it, local) }) merged.add(local)
                    }
                    val bounded = merged.take(ControlPolicy.MAX_HISTORY)
                    updateNotifications(bounded)
                    store.edit { it[NOTIFICATIONS_CACHE] = ControlModels.encodeHistory(bounded) }
                }
                is ControlResult.Err -> fail(answer.reason).also { errors += answer.reason }
            }
            when (val answer = api.releases()) {
                is ControlResult.Ok -> {
                    _releases.value = answer.value.releases
                    store.edit { it[RELEASES_CACHE] = answer.value.releases.encodeReleases() }
                }
                is ControlResult.Err -> fail(answer.reason).also { errors += answer.reason }
            }
            when (val answer = api.latest()) {
                is ControlResult.Ok -> {
                    _latest.value = answer.value
                    store.edit { it[LATEST_CACHE] = answer.value.encodeRelease() }
                }
                is ControlResult.Err -> fail(answer.reason).also { errors += answer.reason }
            }
        } finally {
            _refreshing.value = false
        }
        return if (errors.isEmpty()) {
            RefreshOutcome.Success
        } else {
            RefreshOutcome.Failure(errors.joinToString("; "))
        }
    }

    /** An FCM message is stored as-is; the inbox never claims a read state the server did not send. */
    fun receivedPush(notification: Notification) {
        updateNotifications(ControlPolicy.addNotification(_notifications.value, notification))
        val snapshot = _notifications.value
        scope.launch { store.edit { it[NOTIFICATIONS_CACHE] = ControlModels.encodeHistory(snapshot) } }
    }

    /** Registers only when the person opted in and the token or the app version actually changed. */
    suspend fun registerDevice(token: String): Boolean {
        val appVersion = BuildConfig.VERSION_NAME
        val trimmed = token.trim()
        if (!ControlPolicy.shouldRegisterToken(
                enabledNow(),
                store[DEVICE_TOKEN],
                store[REGISTERED_VERSION],
                trimmed,
                appVersion,
            )
        ) return false
        return when (api.registerDevice(trimmed, appVersion)) {
            is ControlResult.Ok -> {
                store.edit {
                    it[DEVICE_TOKEN] = trimmed
                    it[REGISTERED_VERSION] = appVersion
                }
                true
            }
            is ControlResult.Err -> false
        }
    }

    /**
     * Everything "Apagar conta" means on this device: the FCM token is destroyed, every Control
     * preference (including the cached inbox and the registration) is removed, and notifications
     * stay off. A failed token deletion is not fatal: the local data is still removed.
     */
    suspend fun deleteAccountData() {
        runCatching { Tasks.await(FirebaseMessaging.getInstance().deleteToken()) }
        store.edit { preferences ->
            ControlPolicy.CONTROL_STORED_KEYS.forEach { name ->
                preferences.remove(stringPreferencesKey(name))
            }
            preferences[ENABLED_KEY] = false
        }
        _notifications.value = emptyList()
        _releases.value = emptyList()
        _latest.value = null
        _error.value = null
    }

    private fun fail(reason: String) {
        _error.value = _error.value?.let { "$it; $reason" } ?: reason
    }

    private fun updateNotifications(items: List<Notification>) {
        _notifications.value = items
    }

    private fun readNotifications(): List<Notification> = ControlModels.parseHistory(store[NOTIFICATIONS_CACHE])

    private fun Release.encodeFields() = buildJsonObject {
        id?.let { put("id", it) }
        put("version_name", versionName)
        versionCode?.let { put("version_code", it) }
        releaseNotes?.let { put("release_notes", it) }
        put("is_mandatory", isMandatory)
        publishedAt?.let { put("published_at", it) }
        sha256?.let { put("sha256", it) }
        downloadUrl?.let { put("download_url", it) }
        downloadExpiresIn?.let { put("download_expires_in", it) }
    }

    private fun List<Release>.encodeReleases(): String = buildJsonObject {
        put("count", size)
        put("releases", buildJsonArray { forEach { add(it.encodeFields()) } })
    }.toString()

    private fun Release?.encodeRelease(): String = if (this == null) {
        """{"release":null}"""
    } else {
        buildJsonObject { put("release", encodeFields()) }.toString()
    }

    companion object {
        private val NOTIFICATIONS_CACHE = stringPreferencesKey("revibe_control_notifications")
        private val RELEASES_CACHE = stringPreferencesKey("revibe_control_releases")
        private val LATEST_CACHE = stringPreferencesKey("revibe_control_latest")
        private val DEVICE_TOKEN = stringPreferencesKey("revibe_control_device_token")
        private val REGISTERED_VERSION = stringPreferencesKey("revibe_control_registered_version")
        private val ENABLED_KEY = booleanPreferencesKey("revibe_control_enabled")
    }
}
