package red.elevated.riptide.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import red.elevated.riptide.action.Action
import red.elevated.riptide.action.ActionInfo
import red.elevated.riptide.action.Need
import red.elevated.riptide.action.ShortcutData
import red.elevated.riptide.action.appLabel
import red.elevated.riptide.data.ActionRef

class AppEntry(val pkg: String, val activity: String, val label: String, val icon: ImageBitmap?)

private val appIcons = HashMap<String, ImageBitmap?>()

internal fun appIcon(ctx: Context, pkg: String): ImageBitmap? = synchronized(appIcons) {
    appIcons.getOrPut(pkg) { runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
}

internal suspend fun loadActivities(ctx: Context, intent: Intent): List<AppEntry> = withContext(Dispatchers.IO) {
    val pm = ctx.packageManager
    pm.queryIntentActivities(intent, 0)
        .map { AppEntry(it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(pm).toString(), appIcon(ctx, it.activityInfo.packageName)) }
        .sortedBy { it.label.lowercase() }
}

internal suspend fun loadApps(ctx: Context): List<AppEntry> =
    loadActivities(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)).distinctBy { it.pkg }

private val keys = listOf(
    KeyEvent.KEYCODE_MENU to "Menu",
    KeyEvent.KEYCODE_SEARCH to "Search",
    KeyEvent.KEYCODE_CAMERA to "Camera",
    KeyEvent.KEYCODE_VOLUME_UP to "Volume up",
    KeyEvent.KEYCODE_VOLUME_DOWN to "Volume down",
    KeyEvent.KEYCODE_VOLUME_MUTE to "Mute",
    KeyEvent.KEYCODE_BRIGHTNESS_UP to "Brightness up",
    KeyEvent.KEYCODE_BRIGHTNESS_DOWN to "Brightness down",
    KeyEvent.KEYCODE_SLEEP to "Sleep",
    KeyEvent.KEYCODE_APP_SWITCH to "App switch",
    KeyEvent.KEYCODE_SETTINGS to "Settings",
    KeyEvent.KEYCODE_ESCAPE to "Escape",
    KeyEvent.KEYCODE_DPAD_LEFT to "Arrow left",
    KeyEvent.KEYCODE_DPAD_RIGHT to "Arrow right",
)

/** What a chosen action is called in a list. */
internal fun actionText(ctx: Context, ref: ActionRef): String = when (Action.migrate(ref.type)) {
    Action.APP -> ctx.appLabel(ref.data.substringBefore('/'))
    Action.SHORTCUT -> ShortcutData.label(ref.data).ifBlank { ctx.getString(Action.Shortcut.title) }
    Action.KEYCODE -> {
        val code = ref.data.toIntOrNull()
        ctx.getString(Action.info(Action.KEYCODE).title) + ": " + (keys.firstOrNull { it.first == code }?.second ?: "code ${ref.data}")
    }
    else -> ctx.getString(Action.info(ref.type).title)
}

@Composable
internal fun ActionIcon(ref: ActionRef, fallback: ImageVector) {
    val ctx = LocalContext.current
    val app = if (Action.migrate(ref.type) == Action.APP) remember(ref.data) { appIcon(ctx, ref.data.substringBefore('/')) } else null
    if (app != null) Image(app, null, Modifier.size(40.dp)) else IconBadge(fallback)
}

private fun needText(info: ActionInfo): String? = when (info.need) {
    Need.SHIZUKU -> "Needs Shizuku"
    Need.SECURE_SETTINGS -> "Needs the secure settings permission"
    Need.WRITE_SETTINGS -> "Asks to change system settings"
    else -> null
}

@Suppress("DEPRECATION") // The shortcut extras: still the only way an app hands over a shortcut it made.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPicker(title: String, onDismiss: () -> Unit, onPick: (ActionRef) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var askKey by remember { mutableStateOf(false) }
    val shortcut = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val target = IntentCompat.getParcelableExtra(data, Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java) ?: return@rememberLauncherForActivityResult
        val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME).orEmpty()
        onPick(ActionRef(Action.SHORTCUT, ShortcutData.make(name, target.toUri(Intent.URI_INTENT_SCHEME))))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(0.92f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp))
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf("Actions", "Apps", "Shortcuts").forEachIndexed { i, name ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(name) })
                }
            }
            when (tab) {
                0 -> LazyColumn(Modifier.fillMaxWidth()) {
                    items(listOf(Action.None) + Action.all, key = { it.id }) { info ->
                        val note = listOfNotNull(if (info.note != 0) stringResource(info.note) else null, needText(info)).joinToString(" · ").ifEmpty { null }
                        ItemRow(stringResource(info.title), note, info.icon, onClick = {
                            if (info.id == Action.KEYCODE) askKey = true else onPick(ActionRef(info.id))
                        })
                    }
                }
                1 -> AppList({ loadApps(ctx) }) { onPick(ActionRef(Action.APP, it.pkg)) }
                else -> AppList({ loadActivities(ctx, Intent(Intent.ACTION_CREATE_SHORTCUT)) }, empty = "No app on this phone offers shortcuts of this kind.") {
                    runCatching { shortcut.launch(Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(ComponentName(it.pkg, it.activity))) }
                }
            }
        }
    }
    if (askKey) {
        KeyDialog(onDismiss = { askKey = false }) { code ->
            askKey = false
            onPick(ActionRef(Action.KEYCODE, code.toString()))
        }
    }
}

@Composable
internal fun AppList(load: suspend () -> List<AppEntry>, empty: String = "Nothing here.", trailing: (@Composable (AppEntry) -> Unit)? = null, onClick: (AppEntry) -> Unit) {
    val apps by produceState<List<AppEntry>?>(null) { value = load() }
    val list = apps
    when {
        list == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        list.isEmpty() -> Note(empty, Modifier.padding(top = 16.dp))
        else -> LazyColumn(Modifier.fillMaxWidth()) {
            items(list, key = { it.pkg + "/" + it.activity }) { app ->
                ItemRow(
                    app.label, app.pkg,
                    onClick = { onClick(app) },
                    leading = { if (app.icon != null) Image(app.icon, null, Modifier.size(40.dp)) else IconBadge(Action.App.icon) },
                    trailing = trailing?.let { { it(app) } },
                )
            }
        }
    }
}

@Composable
private fun KeyDialog(onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Key to press") },
        text = {
            Column {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { v -> custom = v.filter(Char::isDigit).take(4) },
                    label = { Text("Android key code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    items(keys) { (code, name) -> ItemRow(name, "Code $code", onClick = { onPick(code) }) }
                }
            }
        },
        confirmButton = { TextButton(enabled = custom.toIntOrNull() != null, onClick = { custom.toIntOrNull()?.let(onPick) }) { Text("Use code") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
