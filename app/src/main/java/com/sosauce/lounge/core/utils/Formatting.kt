package com.sosauce.lounge.core.utils

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item

@Composable
fun formatBytes(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
fun Item.details(): String {
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        (trashedAt ?: updatedAt).toEpochMilliseconds(),
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    )
    val description = if (isFolder) stringResource(R.string.folder) else formatBytes(size)
    return stringResource(R.string.item_details, description, date)
}
