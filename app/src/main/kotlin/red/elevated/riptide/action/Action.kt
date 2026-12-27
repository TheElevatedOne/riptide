package red.elevated.riptide.action

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.ui.graphics.vector.ImageVector
import red.elevated.riptide.R

/** What an action needs beyond the accessibility service. */
enum class Need { NOTHING, SHIZUKU, SECURE_SETTINGS, WRITE_SETTINGS, USAGE_ACCESS, XIAOMI }

class ActionInfo(
    val id: Int,
    @param:StringRes val title: Int,
    val icon: ImageVector,
    val need: Need = Need.NOTHING,
    @param:StringRes val note: Int = 0,
)

/** The actions a gesture can run. The numbers up to 29 are the original app's, so its settings keep their meaning. */
object Action {
    const val NONE = -1
    const val HOME = 1
    const val BACK = 2
    const val RECENTS = 3
    const val POWER_DIALOG = 4
    const val NOTIFICATIONS = 5
    const val QUICK_SETTINGS = 6
    const val SPLIT_SCREEN = 7
    const val KEYBOARD_PICKER = 8
    const val ASSISTANT = 9
    const val PREVIOUS_APP = 11
    const val VOICE_ASSISTANT = 12
    const val APP = 14
    const val SHORTCUT = 15
    const val LOCK_SCREEN = 17
    const val SCREENSHOT = 18
    const val ROTATION_TOGGLE = 19
    const val LAST_APP = 21
    const val ONE_HANDED = 22
    const val VOLUME_PANEL = 23
    const val KILL_APP = 25
    const val NEXT_APP = 26
    const val KEYCODE = 28
    const val TOGGLE_NAVBAR = 29
    const val FLASHLIGHT = 30
    const val MEDIA_PLAY_PAUSE = 31
    const val MEDIA_NEXT = 32
    const val MEDIA_PREVIOUS = 33
    const val CIRCLE_TO_SEARCH = 34

    val None = ActionInfo(NONE, R.string.action_none, Icons.Rounded.Block)

    /** In the order the picker shows them. APP and SHORTCUT have their own tabs there. */
    val all: List<ActionInfo> = listOf(
        ActionInfo(BACK, R.string.action_back, Icons.AutoMirrored.Rounded.ArrowBack),
        ActionInfo(HOME, R.string.action_home, Icons.Rounded.Home),
        ActionInfo(RECENTS, R.string.action_recents, Icons.Rounded.CropSquare),
        ActionInfo(PREVIOUS_APP, R.string.action_previous_app, Icons.AutoMirrored.Rounded.Undo),
        ActionInfo(NEXT_APP, R.string.action_next_app, Icons.AutoMirrored.Rounded.Redo),
        ActionInfo(LAST_APP, R.string.action_last_app, Icons.Rounded.SwapHoriz, note = R.string.action_last_app_note),
        ActionInfo(NOTIFICATIONS, R.string.action_notifications, Icons.Rounded.Notifications),
        ActionInfo(QUICK_SETTINGS, R.string.action_quick_settings, Icons.Rounded.Tune),
        ActionInfo(SPLIT_SCREEN, R.string.action_split_screen, Icons.Rounded.VerticalSplit),
        ActionInfo(ASSISTANT, R.string.action_assistant, Icons.Rounded.Assistant),
        ActionInfo(VOICE_ASSISTANT, R.string.action_voice_assistant, Icons.Rounded.Mic),
        ActionInfo(CIRCLE_TO_SEARCH, R.string.action_circle_to_search, Icons.Rounded.Search),
        ActionInfo(SCREENSHOT, R.string.action_screenshot, Icons.Rounded.Screenshot),
        ActionInfo(LOCK_SCREEN, R.string.action_lock_screen, Icons.Rounded.Lock),
        ActionInfo(POWER_DIALOG, R.string.action_power_dialog, Icons.Rounded.PowerSettingsNew),
        ActionInfo(VOLUME_PANEL, R.string.action_volume_panel, Icons.AutoMirrored.Rounded.VolumeUp),
        ActionInfo(MEDIA_PLAY_PAUSE, R.string.action_media_play_pause, Icons.Rounded.PlayArrow),
        ActionInfo(MEDIA_NEXT, R.string.action_media_next, Icons.Rounded.SkipNext),
        ActionInfo(MEDIA_PREVIOUS, R.string.action_media_previous, Icons.Rounded.SkipPrevious),
        ActionInfo(FLASHLIGHT, R.string.action_flashlight, Icons.Rounded.FlashlightOn),
        ActionInfo(ROTATION_TOGGLE, R.string.action_rotation_toggle, Icons.Rounded.ScreenRotation, Need.WRITE_SETTINGS),
        ActionInfo(KEYBOARD_PICKER, R.string.action_keyboard_picker, Icons.Rounded.Keyboard),
        ActionInfo(ONE_HANDED, R.string.action_one_handed, Icons.Rounded.BackHand, note = R.string.action_one_handed_note),
        ActionInfo(TOGGLE_NAVBAR, R.string.action_toggle_navbar, Icons.Rounded.SpaceBar, Need.SECURE_SETTINGS),
        ActionInfo(KILL_APP, R.string.action_kill_app, Icons.Rounded.Close, Need.SHIZUKU),
        ActionInfo(KEYCODE, R.string.action_keycode, Icons.Rounded.Dialpad, Need.SHIZUKU),
    )

    val App = ActionInfo(APP, R.string.action_app, Icons.Rounded.Apps)
    val Shortcut = ActionInfo(SHORTCUT, R.string.action_shortcut, Icons.Rounded.Link)
    val LinkIcon: ImageVector get() = Icons.Rounded.Link
    val HistoryIcon: ImageVector get() = Icons.Rounded.History

    private val byId: Map<Int, ActionInfo> = (all + App + Shortcut + None).associateBy { it.id }

    /** Actions the original had that are gone map to their nearest relative. */
    fun info(id: Int): ActionInfo = byId[migrate(id)] ?: None

    fun migrate(id: Int): Int = when (id) {
        13, 16 -> ASSISTANT // Google search overlay, voice search
        27 -> KEYCODE // Menu key
        10, 20, 24 -> NONE // app folder, rotation hacks
        else -> if (byId.containsKey(id)) id else NONE
    }
}
