package red.elevated.riptide.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import red.elevated.riptide.anim.Edge

/** The screens and the way between them: a plain stack, pushed by a tap and popped by Back. */
@Composable
fun AppRoot() {
    val stack: SnapshotStateList<String> = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() }),
    ) { mutableStateListOf("home") }
    val go: (String) -> Unit = { if (stack.last() != it) stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(stack.size > 1, back)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(
            targetState = stack.size to stack.last(),
            transitionSpec = {
                val forward = targetState.first >= initialState.first
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { if (forward) it / 10 else -it / 10 }) togetherWith fadeOut(tween(110))
            },
            label = "screens",
        ) { (_, dest) ->
            when {
                dest == "home" -> HomeScreen(go)
                dest == "triggers" -> TriggersScreen(go, back)
                dest.startsWith("trigger:") -> TriggerEditScreen(Edge.valueOf(dest.substringAfter(':')), back)
                dest == "look" -> LookScreen(go, back)
                dest == "look:animation" -> AnimationScreen(back)
                dest == "look:icons" -> IconsScreen(back)
                dest == "look:colours" -> ColoursScreen(back)
                dest == "look:app" -> AppLookScreen(back)
                dest == "feedback" -> FeedbackScreen(back)
                dest == "navbar" -> NavBarScreen(back)
                dest == "rules" -> RulesScreen(go, back)
                dest == "paused" -> PausedAppsScreen(back)
                dest == "advanced" -> AdvancedScreen(go, back)
                dest == "background" -> BackgroundScreen(back)
                dest == "journal" -> JournalScreen(back)
                dest == "backup" -> BackupScreen(back)
                dest == "about" -> AboutScreen(back)
                else -> HomeScreen(go)
            }
        }
    }
}
