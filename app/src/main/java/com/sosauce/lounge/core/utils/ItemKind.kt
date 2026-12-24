package com.sosauce.lounge.core.utils

import android.webkit.MimeTypeMap
import androidx.annotation.DrawableRes
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item

const val DEFAULT_MIME_TYPE = "application/octet-stream"

enum class ItemKind(@param:DrawableRes val icon: Int, val hasThumbnail: Boolean) {
    Folder(R.drawable.folder_filled, false),
    Image(R.drawable.image_filled, true),
    Video(R.drawable.movie_filled, true),
    Audio(R.drawable.music_filled, true),
    Pdf(R.drawable.pdf_filled, true),
    Other(R.drawable.file_filled, false)
}

val Item.kind: ItemKind
    get() {
        if (isFolder) return ItemKind.Folder
        val type = mimeType ?: mimeTypeFromName(name)
        return when {
            type.startsWith("image/") -> ItemKind.Image
            type.startsWith("video/") -> ItemKind.Video
            type.startsWith("audio/") -> ItemKind.Audio
            type == "application/pdf" -> ItemKind.Pdf
            else -> ItemKind.Other
        }
    }

fun mimeTypeFromName(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
        ?: DEFAULT_MIME_TYPE
