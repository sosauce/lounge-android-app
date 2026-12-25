package com.sosauce.lounge.app.navigation

import androidx.navigation3.runtime.NavKey
import com.sosauce.lounge.core.network.Item
import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen : NavKey {

    @Serializable
    data class Folder(val folder: Item? = null) : Screen

    @Serializable
    data object Search : Screen

    @Serializable
    data class FolderPicker(
        val itemsToMove: List<String> = emptyList(),
        val urisToUpload: List<String> = emptyList()
    ) : Screen

    @Serializable
    data class Preview(val item: Item, val isOnMac: Boolean = false) : Screen

    @Serializable
    data class MacFolder(val path: String = "") : Screen

    @Serializable
    data object MacSettings : Screen

    @Serializable
    data object MacTerminal : Screen

    @Serializable
    data object Trash : Screen

    @Serializable
    data object Transfers : Screen

    @Serializable
    data object Settings : Screen
}
