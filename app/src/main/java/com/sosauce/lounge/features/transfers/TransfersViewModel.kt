package com.sosauce.lounge.features.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransfersViewModel(private val manager: TransferManager) : ViewModel() {
    val transfers = manager.transfers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun retry(transfer: Transfer) {
        viewModelScope.launch { manager.retry(transfer.id) }
    }

    fun cancel(transfer: Transfer) {
        viewModelScope.launch { manager.cancel(transfer) }
    }

    fun clearFinished() {
        viewModelScope.launch { manager.clearFinished() }
    }
}
