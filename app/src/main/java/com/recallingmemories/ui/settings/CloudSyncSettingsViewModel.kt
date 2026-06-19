package com.recallingmemories.ui.settings

import androidx.lifecycle.ViewModel
import com.recallingmemories.service.CloudSyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class CloudSyncSettingsViewModel @Inject constructor(
    val cloudSyncService: CloudSyncService
) : ViewModel()