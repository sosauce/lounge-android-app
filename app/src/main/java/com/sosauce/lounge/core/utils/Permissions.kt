package com.sosauce.lounge.core.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.sosauce.lounge.R

fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

fun Context.lacksLocalNetworkAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
            !hasPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)

@Composable
fun rememberDownloadGate(): (startDownload: () -> Unit) -> Unit {
    val context = LocalContext.current
    val askForNotifications = rememberNotificationGate()
    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (isGranted) {
            pendingDownload?.invoke()
        } else {
            Toast.makeText(context, R.string.storage_permission_denied, Toast.LENGTH_LONG).show()
        }
        pendingDownload = null
    }
    return { startDownload ->
        val needsStorage = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                !context.hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (needsStorage) {
            pendingDownload = startDownload
            launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            askForNotifications()
            startDownload()
        }
    }
}

@Composable
fun rememberNotificationGate(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(RequestPermission()) {}
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !context.hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
