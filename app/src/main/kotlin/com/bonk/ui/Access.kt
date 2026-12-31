package com.bonk.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.bonk.BonkAccessibilityService
import com.bonk.R
import com.bonk.bonk

data class Access(val service: Boolean, val usage: Boolean, val notifications: Boolean) {
    val missing: Int get() = listOf(service, usage, notifications).count { !it }

    companion object {
        fun read(context: Context) = Access(
            service = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').mapNotNull(ComponentName::unflattenFromString)
                .any { it == ComponentName(context, BonkAccessibilityService::class.java) },
            usage = context.bonk.usage.hasAccess(),
            notifications = context.bonk.notifier.allowed(),
        )
    }
}

/** Re-read each time the user comes back, since all three are switched on in system settings. */
@Composable
fun rememberAccess(): Access {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Access.read(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = Access.read(context) }
    return access
}

@Composable
fun AccessRows(access: Access) {
    val context = LocalContext.current
    var explain by remember { mutableStateOf(false) }

    fun open(action: String, withPackage: Boolean = false) {
        val intent = Intent(action).apply { if (withPackage) data = Uri.parse("package:${context.packageName}") }
        runCatching { context.startActivity(intent) }.onFailure { context.startActivity(Intent(action)) }
    }

    fun openNotificationSettings() {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) openNotificationSettings()
    }

    AccessRow(0, "Accessibility", "Lets bonk notice scrolling and step in", access.service) { explain = true }
    AccessRow(1, "Usage access", "Lets bonk show your time in each app", access.usage) { open(Settings.ACTION_USAGE_ACCESS_SETTINGS, withPackage = true) }
    AccessRow(2, "Notifications", "Lets bonk send you questions", access.notifications) {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings()
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("What bonk can see") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Accessibility access lets bonk see which app is open, how fast you scroll, and the web address in supported browsers. It also lets bonk recognize short videos and sponsored cards in Instagram and YouTube, cover them, and close the short-video player when you choose Block.")
                    Text("bonk doesn't save what you read or type in other apps. It only goes online to show Instagram or YouTube when you open them here, and never sends what it knows about you.")
                    if (Build.VERSION.SDK_INT >= 33) {
                        Text(
                            "If the switch is grayed out, tap it anyway and close the message. Then open App info for bonk, tap the three dots in the corner and choose Allow restricted settings. The dots only show up after that first tap.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { explain = false; open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }, shapes = ButtonDefaults.shapes()) { Text("Agree and open settings") }
            },
            dismissButton = { TextButton(onClick = { explain = false }, shapes = ButtonDefaults.shapes()) { Text("Not now") } },
        )
    }
}

@Composable
private fun AccessRow(index: Int, title: String, detail: String, on: Boolean, onClick: () -> Unit) = GroupRow(
    index, 3, title = title, detail = detail,
    trailing = {
        if (on) Glyph(R.drawable.ic_check, "On") else FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes()) {
            Text("Turn on", Modifier.clearAndSetSemantics { contentDescription = "Turn on $title" })
        }
    },
)
