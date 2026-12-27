package red.elevated.riptide.action

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.sharp.ArrowBack
import androidx.compose.material.icons.automirrored.sharp.Redo
import androidx.compose.material.icons.automirrored.sharp.Undo
import androidx.compose.material.icons.automirrored.sharp.VolumeUp
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.automirrored.twotone.Redo
import androidx.compose.material.icons.automirrored.twotone.Undo
import androidx.compose.material.icons.automirrored.twotone.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.BackHand
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SpaceBar
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.sharp.Apps
import androidx.compose.material.icons.sharp.Assistant
import androidx.compose.material.icons.sharp.BackHand
import androidx.compose.material.icons.sharp.Close
import androidx.compose.material.icons.sharp.CropSquare
import androidx.compose.material.icons.sharp.Dialpad
import androidx.compose.material.icons.sharp.FlashlightOn
import androidx.compose.material.icons.sharp.Home
import androidx.compose.material.icons.sharp.Keyboard
import androidx.compose.material.icons.sharp.Link
import androidx.compose.material.icons.sharp.Lock
import androidx.compose.material.icons.sharp.Mic
import androidx.compose.material.icons.sharp.Notifications
import androidx.compose.material.icons.sharp.PlayArrow
import androidx.compose.material.icons.sharp.PowerSettingsNew
import androidx.compose.material.icons.sharp.ScreenRotation
import androidx.compose.material.icons.sharp.Screenshot
import androidx.compose.material.icons.sharp.Search
import androidx.compose.material.icons.sharp.SkipNext
import androidx.compose.material.icons.sharp.SkipPrevious
import androidx.compose.material.icons.sharp.SpaceBar
import androidx.compose.material.icons.sharp.SwapHoriz
import androidx.compose.material.icons.sharp.Tune
import androidx.compose.material.icons.sharp.VerticalSplit
import androidx.compose.material.icons.twotone.Apps
import androidx.compose.material.icons.twotone.Assistant
import androidx.compose.material.icons.twotone.BackHand
import androidx.compose.material.icons.twotone.Close
import androidx.compose.material.icons.twotone.CropSquare
import androidx.compose.material.icons.twotone.Dialpad
import androidx.compose.material.icons.twotone.FlashlightOn
import androidx.compose.material.icons.twotone.Home
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Link
import androidx.compose.material.icons.twotone.Lock
import androidx.compose.material.icons.twotone.Mic
import androidx.compose.material.icons.twotone.Notifications
import androidx.compose.material.icons.twotone.PlayArrow
import androidx.compose.material.icons.twotone.PowerSettingsNew
import androidx.compose.material.icons.twotone.ScreenRotation
import androidx.compose.material.icons.twotone.Screenshot
import androidx.compose.material.icons.twotone.Search
import androidx.compose.material.icons.twotone.SkipNext
import androidx.compose.material.icons.twotone.SkipPrevious
import androidx.compose.material.icons.twotone.SpaceBar
import androidx.compose.material.icons.twotone.SwapHoriz
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material.icons.twotone.VerticalSplit
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The drawings the actions' icons are taken from. Rounded is the one the settings screens use themselves. */
enum class IconSet(val title: String) {
    ROUNDED("Rounded"),
    OUTLINED("Outlined"),
    SHARP("Sharp"),
    FILLED("Filled"),
    TWO_TONE("Two-tone"),

    /** Triangle, circle and square for Back, Home and Recents, as on the three-button bar; the rest outlined. */
    CLASSIC("Classic buttons"),
}

/** The icon of each action in each [IconSet]. */
object IconSets {
    fun vector(type: Int, set: IconSet): ImageVector = when (set) {
        IconSet.ROUNDED -> Action.info(type).icon
        IconSet.OUTLINED -> outlined(type)
        IconSet.SHARP -> sharp(type)
        IconSet.FILLED -> filled(type)
        IconSet.TWO_TONE -> twoTone(type)
        IconSet.CLASSIC -> when (type) {
            Action.BACK -> ClassicBack
            Action.HOME -> Icons.Outlined.RadioButtonUnchecked
            Action.RECENTS -> Icons.Outlined.CheckBoxOutlineBlank
            else -> outlined(type)
        }
    }

    /** An outlined triangle that points left, with lines as thick as the circle's and the square's. */
    private val ClassicBack: ImageVector by lazy {
        ImageVector.Builder("ClassicBack", 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes("M19,3.5L5,12L19,20.5ZM17,7.06V16.94L8.86,12Z"),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        ).build()
    }

    private fun outlined(type: Int): ImageVector = when (type) {
        Action.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
        Action.HOME -> Icons.Outlined.Home
        Action.RECENTS -> Icons.Outlined.CropSquare
        Action.PREVIOUS_APP -> Icons.AutoMirrored.Outlined.Undo
        Action.NEXT_APP -> Icons.AutoMirrored.Outlined.Redo
        Action.LAST_APP -> Icons.Outlined.SwapHoriz
        Action.NOTIFICATIONS -> Icons.Outlined.Notifications
        Action.QUICK_SETTINGS -> Icons.Outlined.Tune
        Action.SPLIT_SCREEN -> Icons.Outlined.VerticalSplit
        Action.ASSISTANT -> Icons.Outlined.Assistant
        Action.VOICE_ASSISTANT -> Icons.Outlined.Mic
        Action.CIRCLE_TO_SEARCH -> Icons.Outlined.Search
        Action.SCREENSHOT -> Icons.Outlined.Screenshot
        Action.LOCK_SCREEN -> Icons.Outlined.Lock
        Action.POWER_DIALOG -> Icons.Outlined.PowerSettingsNew
        Action.VOLUME_PANEL -> Icons.AutoMirrored.Outlined.VolumeUp
        Action.MEDIA_PLAY_PAUSE -> Icons.Outlined.PlayArrow
        Action.MEDIA_NEXT -> Icons.Outlined.SkipNext
        Action.MEDIA_PREVIOUS -> Icons.Outlined.SkipPrevious
        Action.FLASHLIGHT -> Icons.Outlined.FlashlightOn
        Action.ROTATION_TOGGLE -> Icons.Outlined.ScreenRotation
        Action.KEYBOARD_PICKER -> Icons.Outlined.Keyboard
        Action.ONE_HANDED -> Icons.Outlined.BackHand
        Action.TOGGLE_NAVBAR -> Icons.Outlined.SpaceBar
        Action.KILL_APP -> Icons.Outlined.Close
        Action.KEYCODE -> Icons.Outlined.Dialpad
        Action.APP -> Icons.Outlined.Apps
        Action.SHORTCUT -> Icons.Outlined.Link
        else -> Icons.Outlined.Block
    }

    private fun sharp(type: Int): ImageVector = when (type) {
        Action.BACK -> Icons.AutoMirrored.Sharp.ArrowBack
        Action.HOME -> Icons.Sharp.Home
        Action.RECENTS -> Icons.Sharp.CropSquare
        Action.PREVIOUS_APP -> Icons.AutoMirrored.Sharp.Undo
        Action.NEXT_APP -> Icons.AutoMirrored.Sharp.Redo
        Action.LAST_APP -> Icons.Sharp.SwapHoriz
        Action.NOTIFICATIONS -> Icons.Sharp.Notifications
        Action.QUICK_SETTINGS -> Icons.Sharp.Tune
        Action.SPLIT_SCREEN -> Icons.Sharp.VerticalSplit
        Action.ASSISTANT -> Icons.Sharp.Assistant
        Action.VOICE_ASSISTANT -> Icons.Sharp.Mic
        Action.CIRCLE_TO_SEARCH -> Icons.Sharp.Search
        Action.SCREENSHOT -> Icons.Sharp.Screenshot
        Action.LOCK_SCREEN -> Icons.Sharp.Lock
        Action.POWER_DIALOG -> Icons.Sharp.PowerSettingsNew
        Action.VOLUME_PANEL -> Icons.AutoMirrored.Sharp.VolumeUp
        Action.MEDIA_PLAY_PAUSE -> Icons.Sharp.PlayArrow
        Action.MEDIA_NEXT -> Icons.Sharp.SkipNext
        Action.MEDIA_PREVIOUS -> Icons.Sharp.SkipPrevious
        Action.FLASHLIGHT -> Icons.Sharp.FlashlightOn
        Action.ROTATION_TOGGLE -> Icons.Sharp.ScreenRotation
        Action.KEYBOARD_PICKER -> Icons.Sharp.Keyboard
        Action.ONE_HANDED -> Icons.Sharp.BackHand
        Action.TOGGLE_NAVBAR -> Icons.Sharp.SpaceBar
        Action.KILL_APP -> Icons.Sharp.Close
        Action.KEYCODE -> Icons.Sharp.Dialpad
        Action.APP -> Icons.Sharp.Apps
        Action.SHORTCUT -> Icons.Sharp.Link
        else -> Icons.Outlined.Block
    }

    private fun filled(type: Int): ImageVector = when (type) {
        Action.BACK -> Icons.AutoMirrored.Filled.ArrowBack
        Action.HOME -> Icons.Filled.Home
        Action.RECENTS -> Icons.Filled.CropSquare
        Action.PREVIOUS_APP -> Icons.AutoMirrored.Filled.Undo
        Action.NEXT_APP -> Icons.AutoMirrored.Filled.Redo
        Action.LAST_APP -> Icons.Filled.SwapHoriz
        Action.NOTIFICATIONS -> Icons.Filled.Notifications
        Action.QUICK_SETTINGS -> Icons.Filled.Tune
        Action.SPLIT_SCREEN -> Icons.Filled.VerticalSplit
        Action.ASSISTANT -> Icons.Filled.Assistant
        Action.VOICE_ASSISTANT -> Icons.Filled.Mic
        Action.CIRCLE_TO_SEARCH -> Icons.Filled.Search
        Action.SCREENSHOT -> Icons.Filled.Screenshot
        Action.LOCK_SCREEN -> Icons.Filled.Lock
        Action.POWER_DIALOG -> Icons.Filled.PowerSettingsNew
        Action.VOLUME_PANEL -> Icons.AutoMirrored.Filled.VolumeUp
        Action.MEDIA_PLAY_PAUSE -> Icons.Filled.PlayArrow
        Action.MEDIA_NEXT -> Icons.Filled.SkipNext
        Action.MEDIA_PREVIOUS -> Icons.Filled.SkipPrevious
        Action.FLASHLIGHT -> Icons.Filled.FlashlightOn
        Action.ROTATION_TOGGLE -> Icons.Filled.ScreenRotation
        Action.KEYBOARD_PICKER -> Icons.Filled.Keyboard
        Action.ONE_HANDED -> Icons.Filled.BackHand
        Action.TOGGLE_NAVBAR -> Icons.Filled.SpaceBar
        Action.KILL_APP -> Icons.Filled.Close
        Action.KEYCODE -> Icons.Filled.Dialpad
        Action.APP -> Icons.Filled.Apps
        Action.SHORTCUT -> Icons.Filled.Link
        else -> Icons.Outlined.Block
    }

    private fun twoTone(type: Int): ImageVector = when (type) {
        Action.BACK -> Icons.AutoMirrored.TwoTone.ArrowBack
        Action.HOME -> Icons.TwoTone.Home
        Action.RECENTS -> Icons.TwoTone.CropSquare
        Action.PREVIOUS_APP -> Icons.AutoMirrored.TwoTone.Undo
        Action.NEXT_APP -> Icons.AutoMirrored.TwoTone.Redo
        Action.LAST_APP -> Icons.TwoTone.SwapHoriz
        Action.NOTIFICATIONS -> Icons.TwoTone.Notifications
        Action.QUICK_SETTINGS -> Icons.TwoTone.Tune
        Action.SPLIT_SCREEN -> Icons.TwoTone.VerticalSplit
        Action.ASSISTANT -> Icons.TwoTone.Assistant
        Action.VOICE_ASSISTANT -> Icons.TwoTone.Mic
        Action.CIRCLE_TO_SEARCH -> Icons.TwoTone.Search
        Action.SCREENSHOT -> Icons.TwoTone.Screenshot
        Action.LOCK_SCREEN -> Icons.TwoTone.Lock
        Action.POWER_DIALOG -> Icons.TwoTone.PowerSettingsNew
        Action.VOLUME_PANEL -> Icons.AutoMirrored.TwoTone.VolumeUp
        Action.MEDIA_PLAY_PAUSE -> Icons.TwoTone.PlayArrow
        Action.MEDIA_NEXT -> Icons.TwoTone.SkipNext
        Action.MEDIA_PREVIOUS -> Icons.TwoTone.SkipPrevious
        Action.FLASHLIGHT -> Icons.TwoTone.FlashlightOn
        Action.ROTATION_TOGGLE -> Icons.TwoTone.ScreenRotation
        Action.KEYBOARD_PICKER -> Icons.TwoTone.Keyboard
        Action.ONE_HANDED -> Icons.TwoTone.BackHand
        Action.TOGGLE_NAVBAR -> Icons.TwoTone.SpaceBar
        Action.KILL_APP -> Icons.TwoTone.Close
        Action.KEYCODE -> Icons.TwoTone.Dialpad
        Action.APP -> Icons.TwoTone.Apps
        Action.SHORTCUT -> Icons.TwoTone.Link
        else -> Icons.Outlined.Block
    }
}
