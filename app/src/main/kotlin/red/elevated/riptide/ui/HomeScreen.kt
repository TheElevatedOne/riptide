package red.elevated.riptide.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.nav.Device
import red.elevated.riptide.nav.NavBarKeeper
import red.elevated.riptide.service.GestureService

internal fun Context.open(intent: Intent): Boolean =
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

internal fun Context.openAppInfo() = open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

/** Counts up every time the screen comes back to the front, to read system state again. */
@Composable
internal fun resumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose {}
    }
    return tick
}

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val config by Prefs.config.collectAsState()
    val running by GestureService.running.collectAsState()
    val status by GestureService.status.collectAsState()
    val tick = resumeTick()
    val accessibilityOn = remember(tick, running) { GestureService.enabledInSettings(ctx) }
    val active = config.enabled && running

    Page("Riptide", onBack = null) {
        val container by animateColorAsState(
            if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            label = "master",
        )
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = container),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                Modifier.clickable { Prefs.update { it.copy(enabled = !it.enabled) } }.padding(horizontal = 24.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Gestures", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            !config.enabled -> "Off"
                            !accessibilityOn -> "Waiting for the accessibility service"
                            !running -> "The service is not running"
                            status?.paused != null -> "Paused: ${status?.paused}"
                            else -> "On · " + config.triggers.filter { it.enabled }.joinToString { it.edge.name.lowercase() }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = config.enabled, onCheckedChange = { on -> Prefs.update { it.copy(enabled = on) } })
            }
        }

        if (!accessibilityOn) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text("Turn on the accessibility service", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Riptide draws its touch strips and presses Back, Home and Recents through an accessibility service. " +
                            "Open the settings, find Riptide under Downloaded apps and switch it on.\n\n" +
                            "If the switch is greyed out: open App info, tap the three dots and choose Allow restricted settings.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { ctx.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Open settings") }
                        OutlinedButton(onClick = { ctx.openAppInfo() }) { Text("App info") }
                    }
                }
            }
        } else if (config.enabled && !running) {
            Note("Android shows the service as on, but it is not running. Switch Riptide off and on again in the accessibility settings.")
        }

        val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        val needNotification = remember(tick) {
            Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        }
        val needNavBar = remember(tick, config.keepNavBarHidden) {
            Device.isXiaomi && !(config.keepNavBarHidden && NavBarKeeper.canWrite(ctx))
        }
        val needBattery = remember(tick) {
            Device.isXiaomi && ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == false
        }
        if (accessibilityOn && (needNavBar || needBattery || (needNotification && config.keepAlive))) {
            Group("Finish setting up") {
                if (needNavBar) {
                    ItemRow("Hide the system navigation bar", "Riptide can keep the three buttons away on ${Device.systemName}", Icons.Rounded.SpaceBar, onClick = { go("navbar") })
                }
                if (needBattery) {
                    ItemRow(
                        "Let Riptide run in the background",
                        "In App info set Battery saver to No restrictions and turn on Autostart",
                        Icons.Rounded.BatteryChargingFull,
                        onClick = { ctx.openAppInfo() },
                    )
                }
                if (needNotification && config.keepAlive) {
                    ItemRow(
                        "Allow the silent notification",
                        "It stops the system from freezing the gestures; you can hide it afterwards",
                        Icons.Rounded.NotificationsActive,
                        onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    )
                }
            }
        }

        Group("Gestures") {
            ItemRow("Triggers", "Edges, sizes and what each swipe does", Icons.Rounded.Swipe, onClick = { go("triggers") })
            ItemRow("Look and feel", "Animation, size and colours", Icons.Rounded.Palette, onClick = { go("look") })
            ItemRow("Sound and vibration", "Feedback and hold time", Icons.Rounded.Vibration, onClick = { go("feedback") })
        }
        Group("System") {
            ItemRow("Navigation bar", "Hide the system's buttons", Icons.Rounded.SpaceBar, onClick = { go("navbar") })
            ItemRow("Pause rules", "Lock screen, fullscreen, keyboard, chosen apps", Icons.Rounded.PauseCircle, onClick = { go("rules") })
            ItemRow("Advanced", "Keep alive, tap through, automation, diagnostics", Icons.Rounded.Build, onClick = { go("advanced") })
        }
        Group("More") {
            ItemRow("Backup", "Save or load your settings", Icons.Rounded.Save, onClick = { go("backup") })
            ItemRow("Help and about", null, Icons.Rounded.Info, onClick = { go("about") })
        }
        if (!accessibilityOn) {
            Note("Nothing is read from the screen and Riptide has no internet access.")
        } else {
            ItemRow("Accessibility settings", null, Icons.Rounded.Accessibility, onClick = { ctx.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        }
    }
}
