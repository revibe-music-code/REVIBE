/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dd3boh.outertune.control.ControlModels.Release
import com.dd3boh.outertune.control.ControlRepository
import com.dd3boh.outertune.control.ControlUpdateInstaller
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ControlViewModel @Inject constructor(
    val repository: ControlRepository,
    val installer: ControlUpdateInstaller,
) : ViewModel() {
    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun setEnabled(value: Boolean) {
        viewModelScope.launch { repository.setEnabled(value) }
    }

    fun download(release: Release) {
        viewModelScope.launch { installer.download(release) }
    }
}
