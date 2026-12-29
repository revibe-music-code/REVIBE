/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.dd3boh.outertune.R
import com.dd3boh.outertune.control.ControlModels.Release
import com.dd3boh.outertune.control.ControlUpdateInstaller
import com.dd3boh.outertune.ui.component.ColumnWithContentPadding
import com.dd3boh.outertune.ui.component.FloatingTopBar
import com.dd3boh.outertune.ui.component.PreferenceEntry
import com.dd3boh.outertune.ui.component.PreferenceGroupTitle
import com.dd3boh.outertune.ui.component.SwitchPreference
import com.dd3boh.outertune.ui.theme.RevibeBrand
import com.dd3boh.outertune.viewmodels.ControlViewModel

/** The app's own front door to ReVibe Control: what was published, and nothing that was not. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReVibeControlSettings(
    navController: NavController,
    @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
    viewModel: ControlViewModel = hiltViewModel(),
) {
    val enabled by viewModel.repository.enabled.collectAsStateWithLifecycle(initialValue = true)
    val notifications by viewModel.repository.notifications.collectAsStateWithLifecycle(initialValue = emptyList())
    val releases by viewModel.repository.releases.collectAsStateWithLifecycle(initialValue = emptyList())
    val latest by viewModel.repository.latest.collectAsStateWithLifecycle(initialValue = null)
    val refreshing by viewModel.repository.refreshing.collectAsStateWithLifecycle(initialValue = false)
    val error by viewModel.repository.error.collectAsStateWithLifecycle(initialValue = null)
    val installState by viewModel.installer.state.collectAsStateWithLifecycle(
        initialValue = ControlUpdateInstaller.State.Idle,
    )
    val context = LocalContext.current
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun onEnabledChange(value: Boolean) {
        viewModel.setEnabled(value)
        // Only an explicit opt-in asks Android 13+ for the permission. The inbox works without it.
        if (value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @Composable
    fun releaseRow(release: Release) {
        val canDownload = release.hasUsableDigest && !release.downloadUrl.isNullOrBlank()
        PreferenceEntry(
            title = {
                Text(
                    listOfNotNull(
                        release.versionName,
                        release.versionCode?.let { "($it)" },
                        if (release.isMandatory) stringResource(R.string.revibe_control_mandatory) else null,
                    ).joinToString(" "),
                )
            },
            description = listOfNotNull(release.publishedAt, release.releaseNotes).joinToString(" · ")
                .ifBlank { null },
            onClick = null,
            trailingContent = {
                if (canDownload) {
                    Button(onClick = { viewModel.download(release) }) {
                        Text(stringResource(R.string.revibe_control_download))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.revibe_control_digest_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
    }

    ColumnWithContentPadding(
        modifier = Modifier.fillMaxHeight(),
        columnModifier = Modifier.padding(horizontal = 16.dp),
    ) {
        PreferenceGroupTitle(title = stringResource(R.string.revibe_control_title))
        if (RevibeBrand.seasonActive()) {
            Text(
                text = stringResource(R.string.revibe_season_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            SwitchPreference(
                title = { Text(stringResource(R.string.revibe_control_enable)) },
                checked = enabled,
                onCheckedChange = ::onEnabledChange,
            )
            PreferenceEntry(
                title = { Text(stringResource(R.string.revibe_control_refresh)) },
                icon = { Icon(Icons.Rounded.Refresh, null) },
                description = if (refreshing) stringResource(R.string.revibe_control_verifying) else null,
                onClick = { viewModel.refresh() },
            )
            error?.let {
                Text(
                    text = stringResource(R.string.revibe_control_error, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        PreferenceGroupTitle(title = stringResource(R.string.revibe_control_notifications_title))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            if (notifications.isEmpty()) {
                Text(
                    text = stringResource(R.string.revibe_control_empty_notifications),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                notifications.forEach { item ->
                    PreferenceEntry(
                        title = { Text(item.title) },
                        description = listOfNotNull(item.category, item.publishedAt, item.message)
                            .joinToString(" · "),
                        icon = { Icon(Icons.Rounded.CloudDownload, null) },
                        onClick = null,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        PreferenceGroupTitle(title = stringResource(R.string.revibe_control_updates_title))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            latest?.let { release ->
                Text(
                    text = stringResource(R.string.revibe_control_latest),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                releaseRow(release)
            }
            when (val state = installState) {
                is ControlUpdateInstaller.State.Downloading -> Text(
                    text = "${state.bytes}" + state.total?.let { " / $it" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                ControlUpdateInstaller.State.Verifying -> Text(
                    text = stringResource(R.string.revibe_control_verifying),
                    modifier = Modifier.padding(16.dp),
                )
                ControlUpdateInstaller.State.Verified -> PreferenceEntry(
                    title = { Text(stringResource(R.string.revibe_control_install)) },
                    onClick = { viewModel.installer.install() },
                )
                is ControlUpdateInstaller.State.Failed -> Text(
                    text = stringResource(failureText(state.why)),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp),
                )
                ControlUpdateInstaller.State.Idle -> Unit
            }
            Text(
                text = stringResource(R.string.revibe_control_updates_title),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (releases.isEmpty()) {
                Text(
                    text = stringResource(R.string.revibe_control_empty_releases),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                releases.forEach { release -> releaseRow(release) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    FloatingTopBar(title = stringResource(R.string.revibe_control_title), navController = navController)
}

@Composable
private fun failureText(why: ControlUpdateInstaller.Failure) = when (why) {
    ControlUpdateInstaller.Failure.NoDigest -> R.string.revibe_control_digest_missing
    ControlUpdateInstaller.Failure.DigestMismatch -> R.string.revibe_control_digest_mismatch
    ControlUpdateInstaller.Failure.PackageMismatch -> R.string.revibe_control_package_mismatch
    ControlUpdateInstaller.Failure.SignatureMismatch -> R.string.revibe_control_signature_mismatch
    ControlUpdateInstaller.Failure.Downgrade -> R.string.revibe_control_downgrade
    ControlUpdateInstaller.Failure.Download, ControlUpdateInstaller.Failure.Unreadable -> R.string.revibe_control_download_failed
}
