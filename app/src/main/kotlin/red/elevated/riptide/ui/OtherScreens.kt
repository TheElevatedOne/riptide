package red.elevated.riptide.ui

import androidx.compose.material.icons.rounded.BatteryChargingFull
import red.elevated.riptide.nav.Background
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import red.elevated.riptide.BuildConfig
import red.elevated.riptide.automation.AutomationReceiver
import red.elevated.riptide.data.Backup
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.log.Journal
import red.elevated.riptide.nav.Device
import red.elevated.riptide.nav.NavBarKeeper
import red.elevated.riptide.nav.Privileged
import red.elevated.riptide.service.GestureService

private fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

private fun Context.copy(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Riptide", text))
}

@Composable
fun FeedbackScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    Page("Sound and vibration", back) {
        Group("Vibration") {
            SwitchRow("Use the system's haptics", "The short tick the keyboard gives, at the strength set in system settings", config.systemHaptics) { on ->
                Prefs.update { it.copy(systemHaptics = on) }
            }
            SliderRow("Own strength", config.hapticLevel, 0..16, enabled = !config.systemHaptics, label = { if (it == 0) "Off" else it.toString() }) { v ->
                Prefs.update { it.copy(hapticLevel = v) }
            }
        }
        Group("Sound") {
            SwitchRow("Pop sound", "A soft blip when a swipe picks an action", config.sound) { on -> Prefs.update { it.copy(sound = on) } }
        }
        Group("Swipe and hold") {
            SliderRow("Hold time", config.holdMs, 60..600, step = 10, label = { "$it ms" }) { v -> Prefs.update { it.copy(holdMs = v) } }
        }
        Note("The hold action is picked when the finger has gone far in from the edge and rests there for this long. The original app used 130 ms.")
    }
}

@Composable
fun NavBarScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val config by Prefs.config.collectAsState()
    val tick = resumeTick()
    var changes by remember { mutableIntStateOf(0) }
    val canWrite = remember(tick, changes) { NavBarKeeper.canWrite(ctx) }
    val shizuku = remember(tick, changes) { Privileged.available() }
    val command = Privileged.adbCommand(ctx)

    Page("Navigation bar", back) {
        Note(
            if (Device.isXiaomi) {
                "${Device.systemName} only offers its own gestures with its own launcher, and shows three buttons with any other. " +
                    "Riptide can keep those buttons hidden and puts them back when you switch Riptide off."
            } else {
                "Hiding the system's buttons this way works on Xiaomi phones (HyperOS, MIUI). On other phones choose gesture " +
                    "navigation in the system settings; Riptide's strips then lie over the system's gesture area."
            },
        )
        Group("Permission") {
            ItemRow(
                "Change secure settings",
                if (canWrite) "Granted" else "Not granted. Android only gives it through Shizuku or a computer.",
            )
            if (!canWrite) {
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = shizuku,
                        onClick = {
                            Privileged.request { ok ->
                                if (!ok) ctx.toast("Shizuku did not allow it") else Privileged.grantSecureSettings(ctx) { done ->
                                    ctx.toast(if (done) "Permission granted" else "The grant did not work")
                                    if (done && Device.isXiaomi) {
                                        Prefs.update { it.copy(keepNavBarHidden = true) }
                                        if (GestureService.running.value && Prefs.config.value.enabled) NavBarKeeper.hide(ctx)
                                    }
                                    changes++
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (shizuku) "Grant with Shizuku" else "Shizuku is not running") }
                    Text("Or from a computer with USB debugging:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SelectionContainer { Text(command, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                    OutlinedButton(onClick = { ctx.copy(command); ctx.toast("Copied") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.ContentCopy, null)
                        Text("  Copy the command")
                    }
                }
            }
        }
        Group("System buttons") {
            SwitchRow(
                "Keep the navigation bar hidden",
                when {
                    !canWrite -> "Needs the permission above"
                    !Device.isXiaomi -> "Made for Xiaomi phones; it may do nothing here"
                    else -> "Also after a restart or when the system brings it back"
                },
                config.keepNavBarHidden && canWrite,
                enabled = canWrite,
            ) { on -> Prefs.update { it.copy(keepNavBarHidden = on) } }
            SwitchRow(
                "Reach over the system's gesture area",
                "The strips also cover the rows the system keeps for its own swipes, so a swipe from the very edge is Riptide's",
                config.coverSystemArea,
            ) { on -> Prefs.update { it.copy(coverSystemArea = on) } }
            ItemRow("System navigation settings", "Buttons or gestures", onClick = {
                if (!ctx.open(Intent("com.android.settings.NAVIGATION_MODE_SETTINGS"))) ctx.open(Intent(Settings.ACTION_SETTINGS))
            })
        }
        if (Device.isXiaomi) {
            Note("If a MacroDroid or Tasker macro hides the bar for you, you can switch that macro off once this is on: two things writing the same setting only get in each other's way.")
        }
    }
}

@Composable
fun RulesScreen(go: (String) -> Unit, back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    Page("Pause rules", back) {
        Group("Pause the gestures") {
            SwitchRow("On the lock screen", null, config.pauseOnLockScreen) { on -> Prefs.update { it.copy(pauseOnLockScreen = on) } }
            SwitchRow("In fullscreen landscape", "Games and videos", config.pauseInFullscreenLandscape) { on ->
                Prefs.update { it.copy(pauseInFullscreenLandscape = on) }
            }
            ItemRow(
                "In chosen apps",
                if (config.pausedApps.isEmpty()) "None" else "${config.pausedApps.size} chosen",
                onClick = { go("paused") },
            )
        }
        Group("Be careful") {
            SwitchRow("Swipe twice in fullscreen", "The first swipe only buzzes; a second one within 2.5 seconds works", config.confirmInFullscreen) { on ->
                Prefs.update { it.copy(confirmInFullscreen = on) }
            }
            SwitchRow("Side strips stay above the keyboard", "So the keys at the edge can be typed", config.sidesAvoidKeyboard) { on ->
                Prefs.update { it.copy(sidesAvoidKeyboard = on) }
            }
        }
        Note("While paused the strips stay in place but let every touch through. They are never removed, because HyperOS freezes an app that has no window left.")
    }
}

@Composable
fun PausedAppsScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val config by Prefs.config.collectAsState()
    var query by remember { mutableStateOf("") }
    val all by produceState<List<AppEntry>?>(null) { value = loadApps(ctx) }
    Page("Paused apps", back, scroll = false) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val list = all?.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
            ?.sortedByDescending { it.pkg in config.pausedApps }
        if (list != null) {
            AppList({ list }, trailing = { app -> Checkbox(checked = app.pkg in config.pausedApps, onCheckedChange = null) }) { app ->
                Prefs.update { c -> c.copy(pausedApps = if (app.pkg in c.pausedApps) c.pausedApps - app.pkg else c.pausedApps + app.pkg) }
            }
        }
    }
}

/** What stops a system from putting the gestures to sleep: Shizuku sets it, or the user does by hand. */
@Composable
fun BackgroundScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val seen = resumeTick()
    val opens = remember(tick, seen) { Background.mayOpenApps(ctx) != false }
    val free = remember(tick, seen) { Background.unrestricted(ctx) } && opens
    val shizuku = remember(tick, seen) { Privileged.available() }
    Page("Running in the background", back) {
        Group("With Shizuku") {
            ItemRow(
                if (free) "Allowed" else "Allow it with Shizuku",
                result ?: when {
                    !shizuku -> "Shizuku is not running. Start it, then come back here"
                    free -> "Battery optimisation is off for Riptide. Tap to set everything again"
                    else -> "Switches battery optimisation off for Riptide and lets it start and run by itself" +
                        if (Device.isXiaomi) " and open other apps" else ""
                },
                Icons.Rounded.BatteryChargingFull,
                enabled = shizuku && !busy,
                onClick = {
                    busy = true
                    Privileged.request { granted ->
                        if (!granted) {
                            busy = false
                            result = "Shizuku did not give its permission"
                        } else {
                            Background.allow(ctx) { ok, failed ->
                                busy = false
                                tick++
                                result = (if (ok.isEmpty()) "" else "Set: ${ok.joinToString()}. ") +
                                    if (failed.isEmpty()) "" else "Not set on this phone: ${failed.joinToString()}"
                            }
                        }
                    }
                },
            )
        }
        Note("This needs Shizuku once. What it sets stays after a restart, also when Shizuku is not running then.")
        Group("By hand") {
            if (Device.isXiaomi) {
                ItemRow("Battery saver", "Choose No restrictions", onClick = { if (!ctx.open(Background.batterySaverScreen(ctx))) ctx.openAppInfo() })
                ItemRow("Autostart", "Switch Riptide on in the list", onClick = { if (!ctx.open(Background.autostartScreen())) ctx.openAppInfo() })
                ItemRow(
                    "Open other apps",
                    if (opens) "Allowed" else "Switch on Open new windows while running in the background. Without it ${Device.systemName} blocks Previous app, Next app and Open app",
                    onClick = { if (!ctx.open(Background.otherPermissionsScreen(ctx))) ctx.openAppInfo() },
                )
                ItemRow("Lock Riptide in Recents", "Open Recents, long-press Riptide and tap the lock")
            } else {
                ItemRow("Battery", "In App info, set battery use to Unrestricted", onClick = { ctx.openAppInfo() })
            }
        }
        Group("Keep-alive service") {
            SwitchRow(
                "Keep alive",
                "A foreground service that stops the system from freezing the gestures",
                config.keepAlive,
            ) { on -> Prefs.update { it.copy(keepAlive = on) } }
        }
        Note(
            "The keep-alive service needs no notification permission. Its silent notification only shows when you allow " +
                "notifications for Riptide; without that it runs just the same.",
        )
    }
}

@Composable
fun AdvancedScreen(go: (String) -> Unit, back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    Page("Advanced", back) {
        Group("Reliability") {
            ItemRow(
                "Running in the background",
                "Battery, autostart and the keep-alive service",
                onClick = { go("background") },
            )
            SwitchRow(
                "Pass taps through",
                "A touch on a strip that never becomes a swipe is tapped again on the app underneath",
                config.tapReplay,
            ) { on -> Prefs.update { it.copy(tapReplay = on) } }
        }
        Group("Automation") {
            SwitchRow("Let other apps switch the gestures", "For MacroDroid, Tasker and adb", config.automation) { on ->
                Prefs.update { it.copy(automation = on) }
            }
            if (config.automation) {
                SelectionContainer {
                    Text(
                        "Send a broadcast to package ${BuildConfig.APPLICATION_ID} with one of these actions:\n" +
                            "${AutomationReceiver.PAUSE}\n${AutomationReceiver.RESUME}\n${AutomationReceiver.TOGGLE}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    )
                }
            }
        }
        Group("Troubleshooting") {
            SwitchRow("Show the trigger zones", "Tints the touch strips red", config.showTriggers) { on -> Prefs.update { it.copy(showTriggers = on) } }
            ItemRow("Diagnostics", "What the service did and what went wrong, to send with a bug report", onClick = { go("journal") })
        }
    }
}

private fun report(ctx: Context): String {
    val status = GestureService.status.value
    return buildString {
        appendLine("Riptide ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}), ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, ${Device.systemName}")
        appendLine("accessibility switch: ${GestureService.enabledInSettings(ctx)}, service running: ${GestureService.running.value}")
        appendLine("secure settings: ${NavBarKeeper.canWrite(ctx)}, bar hidden: ${NavBarKeeper.isHidden(ctx)}, Shizuku: ${Privileged.available()}")
        if (status != null) appendLine("display: ${status.screen}\npaused: ${status.paused}\nstrips: ${status.strips}")
        appendLine("settings: ${Prefs.config.value.copy(pausedApps = emptySet()).toJson()}")
        appendLine()
        append(Journal.text())
    }
}

@Composable
fun JournalScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val lines by Journal.entries.collectAsState()
    val state = rememberLazyListState()
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) state.scrollToItem(lines.size - 1) }
    Page(
        "Diagnostics", back, scroll = false,
        actions = {
            IconButton(onClick = { ctx.copy(report(ctx)); ctx.toast("Copied") }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
            IconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(ctx)).putExtra(Intent.EXTRA_SUBJECT, "Riptide diagnostics")
                ctx.open(Intent.createChooser(send, "Share diagnostics"))
            }) { Icon(Icons.Rounded.Share, "Share") }
            IconButton(onClick = { Journal.clear() }) { Icon(Icons.Rounded.Delete, "Clear") }
        },
    ) {
        if (lines.isEmpty()) Note("Nothing has happened yet.")
        LazyColumn(Modifier.fillMaxWidth(), state = state) {
            items(lines) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp))
            }
        }
    }
}

@Composable
fun BackupScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Backup.MIME)) { uri ->
        if (uri != null) ctx.toast(if (Backup.export(ctx, uri)) "Saved" else "Could not save")
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            ctx.toast(
                when (Backup.import(ctx, uri)) {
                    Backup.Result.OK -> "Settings loaded"
                    Backup.Result.OLD_APP -> "Look and feel taken over from the old Fluid Navigation Gestures"
                    Backup.Result.FAILED -> "That file is not a Riptide backup"
                },
            )
        }
    }
    Page("Backup", back) {
        Group("Your settings") {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { save.launch(Backup.FILE_NAME) }, modifier = Modifier.weight(1f)) { Text("Save to a file") }
                FilledTonalButton(onClick = { load.launch(arrayOf("application/json", "application/zip", "application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f)) { Text("Load a file") }
            }
        }
        Note("A backup zip of the original Fluid Navigation Gestures can be loaded too. Its animation, sizes, colours, vibration and paused apps are taken over. Its triggers are stored in a database of their own and have to be set again.")
        Group("Start over") {
            ItemRow("Reset all settings", "Back to how Riptide was installed", onClick = {
                Prefs.update { c -> red.elevated.riptide.data.Config(enabled = c.enabled) }
                ctx.toast("Settings reset")
            })
        }
    }
}

@Composable
fun AboutScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    Page("Help and about", back) {
        Group("How it works") {
            ItemRow("Swipe", "Swipe in from an edge and lift: the first action of that section runs")
            ItemRow("Swipe and hold", "Swipe further in or rest the finger: the icon changes and the second action runs when you lift")
            ItemRow("Swipe along", "Slide along the bottom edge to switch between apps. Every edge has two such actions")
            ItemRow("Change your mind", "Move the finger back to the edge before lifting and nothing happens")
        }
        Group("If gestures stop working") {
            ItemRow("Check the service", "Home screen of Riptide shows whether the accessibility service runs", onClick = { ctx.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
            ItemRow("Battery and autostart", "Advanced → Running in the background sets both, with Shizuku in one tap")
            ItemRow("Lock Riptide in Recents", "On HyperOS: open Recents, long-press Riptide and tap the lock")
        }
        Group("About") {
            ItemRow("Riptide ${BuildConfig.VERSION_NAME}", "A rewrite of Fluid Navigation Gestures for Android 10 to 17")
            ItemRow("Source code", "github.com/TheElevatedOne/riptide · GPL-3.0-or-later", onClick = {
                ctx.open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/TheElevatedOne/riptide")))
            })
            ItemRow("Thanks", "Francisco Barroso for the original app and its gestures · HyperGesture for what HyperOS needs · Rebound for the spring maths · Shizuku")
        }
        Note("Riptide has no internet access, shows no ads and collects nothing.")
    }
}
