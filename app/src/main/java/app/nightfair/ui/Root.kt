package app.nightfair.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.nightfair.BuildConfig
import app.nightfair.data.Book
import app.nightfair.data.Profile
import app.nightfair.data.Store
import app.nightfair.data.Tent
import kotlinx.coroutines.launch

/** Where the player is. */
sealed class Screen {
    data object Fair : Screen()
    data class TentPage(val tent: Tent) : Screen()
    data class Play(val tent: Tent, val level: Int, val kind: Kind = Kind.SHOW, val attempt: Int = 0) : Screen()
    data object Pets : Screen()
    data object Road : Screen()
    data object Settings : Screen()
}

enum class Kind { SHOW, MOON, TRAVEL }

private val Screen.depth get() = when (this) { Screen.Fair -> 0; is Screen.Play -> 2; else -> 1 }

/** Every tent and town open, for looking things over in a debug build (-Popenall). */
val OPEN_ALL get() = BuildConfig.OPEN_ALL

@Composable
fun Root(store: Store, open: String?) {
    val profile by store.profile.collectAsState(initial = null)
    val settings by store.settings.collectAsState(initial = app.nightfair.data.Settings())
    var screen by remember { mutableStateOf<Screen>(Screen.Fair) }
    // `--es open pet:<id>` opens the prizes with that pet's card up (for screenshots)
    var petCard by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    Haptics.on = settings.haptics
    val p = profile ?: return

    LaunchedEffect(Unit) {
        store.update { Book.freshWishes(it, OPEN_ALL) }
        open?.let { o ->
            Tent.of(o)?.let { screen = Screen.TentPage(it) }
            if (o.startsWith("play:")) Tent.of(o.removePrefix("play:"))?.let { screen = Screen.Play(it, p.next(it)) }
            if (o.startsWith("pet:")) { petCard = o.removePrefix("pet:").toIntOrNull(); screen = Screen.Pets }
            when (o) { "pets" -> screen = Screen.Pets; "road" -> screen = Screen.Road; "settings" -> screen = Screen.Settings }
        }
    }
    LaunchedEffect(p.wishesDay) { if (p.wishesDay != app.nightfair.data.today()) store.update { Book.freshWishes(it, OPEN_ALL) } }

    BackHandler(screen != Screen.Fair) {
        screen = when (val s = screen) { else -> Screen.Fair }
    }
    val go: (Screen) -> Unit = { screen = it }
    val save: ((Profile) -> Profile) -> Unit = { f -> scope.launch { store.update(f) } }

    WithClock {
    AnimatedContent(screen, transitionSpec = {
        // deeper screens come forward, going back sinks them away
        val deeper = targetState.depth > initialState.depth
        (fadeIn(tween(260)) + scaleIn(tween(320), initialScale = if (deeper) 0.94f else 1.04f)) togetherWith
            (fadeOut(tween(200)) + scaleOut(tween(260), targetScale = if (deeper) 1.04f else 0.94f))
    }, label = "screen") { s ->
        when (s) {
            Screen.Fair -> FairScreen(p, go, save)
            is Screen.TentPage -> TentScreen(s.tent, p, go, save)
            is Screen.Play -> PlayScreen(s, p, go, store)
            Screen.Pets -> PetsScreen(p, go, save, petCard)
            Screen.Road -> RoadScreen(p, go)
            Screen.Settings -> SettingsScreen(settings, go) { f -> scope.launch { store.setSettings(f) } }
        }
    }
    }
}
