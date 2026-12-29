/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dd3boh.outertune.R

/**
 * Bump when either legal document changes so everyone has to accept the new version.
 * 2 (2.0): HYO presented as the developer, red-brand reissue, and the acceptance is now
 * recorded with an epoch-ms timestamp (LegalAcceptedAtKey) besides the version.
 */
const val LEGAL_VERSION = 2

/** The shared legal text is Markdown; the gate shows it as plain, readable Android text. */
private fun String.asLegalText(): String = lineSequence().joinToString("\n") { line ->
    line.replace(Regex("^#{1,6}\\s*"), "")
        .replace("**", "")
        .replace(Regex("^\\s*[-*]\\s+"), "• ")
}

/**
 * First gate of the app. The login screen, the setup wizard, the tour and playback are all behind
 * this screen: a person can only move on after reading both documents and ticking the one box that
 * accepts them together. Refusing keeps them here and asks them to uninstall the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalGateScreen(onAccept: () -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var accepted by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }

    val terms = remember {
        context.resources.openRawResource(R.raw.terms_of_use).bufferedReader().use { it.readText() }.asLegalText()
    }
    val privacy = remember {
        context.resources.openRawResource(R.raw.privacy_policy).bufferedReader().use { it.readText() }.asLegalText()
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.legal_title)) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.revibe_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.legal_terms_tab)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.legal_privacy_tab)) },
                )
            }
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
            ) {
                Text(
                    text = if (tab == 0) terms else privacy,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Checkbox(checked = accepted, onCheckedChange = { accepted = it })
                Text(
                    text = stringResource(R.string.legal_accept),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onAccept,
                enabled = accepted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.legal_continue))
            }
            TextButton(
                onClick = { refused = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.legal_decline))
            }
        }
    }

    if (refused) {
        AlertDialog(
            onDismissRequest = { refused = false },
            title = { Text(stringResource(R.string.legal_decline_title)) },
            text = { Text(stringResource(R.string.legal_decline_body)) },
            confirmButton = {
                TextButton(onClick = { refused = false }) {
                    Text(stringResource(R.string.legal_back))
                }
            },
        )
    }
}
