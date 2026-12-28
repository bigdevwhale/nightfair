package app.nightfair

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.nightfair.data.Book
import app.nightfair.data.Lang
import app.nightfair.data.PetState
import app.nightfair.data.Profile
import app.nightfair.data.Tent
import app.nightfair.data.today
import app.nightfair.game.balloons.BalloonLevel
import app.nightfair.game.gallery.GalleryLevel
import app.nightfair.game.match.MatchLevel
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.wagons.WagonLevel
import app.nightfair.ui.C
import app.nightfair.ui.FairScreen
import app.nightfair.ui.FairTheme
import app.nightfair.ui.Look
import app.nightfair.ui.PetsScreen
import app.nightfair.ui.RoadScreen
import app.nightfair.ui.TentScreen
import app.nightfair.ui.play.BalloonScreen
import app.nightfair.ui.play.Ending
import app.nightfair.ui.play.GalleryScreen
import app.nightfair.ui.play.Helper
import app.nightfair.ui.play.MatchScreen
import app.nightfair.ui.play.MirrorScreen
import app.nightfair.ui.play.WagonScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The main screens and every game, drawn to PNGs (`-Prender`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class RenderScreens {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out by lazy { File(System.getProperty("render.out") ?: "build/art", "screens").apply { mkdirs() } }

    private val p = Book.freshWishes(Profile(
        greeted = true, town = 4, tickets = 146, sweets = 38,
        stars = mapOf("caramel" to "3".repeat(44), "gallery" to "2".repeat(37), "balloons" to "3".repeat(29), "mirrors" to "2".repeat(18), "wagons" to "3".repeat(24), "garlands" to "3".repeat(16), "flags" to "2".repeat(6)),
        pets = mapOf(10 to PetState(3, 30), 0 to PetState(2, 50), 4 to PetState(1, 14), 2 to PetState(3, 20), 3 to PetState(2, 8)),
        helpers = mapOf("caramel" to 0, "gallery" to 2, "balloons" to 4, "mirrors" to 10, "wagons" to 3, "garlands" to 2, "flags" to 0),
        days = (0L..5L).map { today() - it }, last = "garlands",
    ))
    private val helper = Helper(app.nightfair.data.PETS[0].art, 2, 3, "", "")
    private val end = Ending { _, _ -> }

    private fun shot(name: String, content: @Composable () -> Unit) {
        Lang.ru = System.getProperty("render.lang") != "en"
        rule.mainClock.autoAdvance = false
        rule.setContent { FairTheme { Box(Modifier.fillMaxSize().background(C.night)) { content() } } }
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            File(out, "$name.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun fair() = shot("1-fair") { FairScreen(p, {}, {}) }
    private fun demos(name: String, time: Float) = shot(name) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            for (t in listOf(Tent.GARLANDS, Tent.FLAGS, Tent.CARAMEL, Tent.GALLERY))
                androidx.compose.runtime.CompositionLocalProvider(app.nightfair.ui.LocalClock provides androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(time) }) {
                    app.nightfair.ui.GameDemo(t, Modifier.weight(1f).fillMaxSize().padding(androidx.compose.ui.unit.Dp(14f)), Look.backdrop(t, 1, 30))
                }
        }
    }
    @Test fun demosA() = demos("1b-demo-a", 1.0f)
    @Test fun demosB() = demos("1c-demo-b", 1.3f)
    @Test fun demosC() = demos("1d-demo-c", 1.75f)
    @Test fun tent() = shot("2-tent") { TentScreen(Tent.GALLERY, p, {}, {}) }
    @Test fun settings() = shot("3b-settings") { app.nightfair.ui.SettingsScreen(app.nightfair.data.Settings(), {}, {}) }
    @Test fun pets() = shot("3-pets") { PetsScreen(p, {}, {}) }
    @Test fun pet() = shot("3c-pet") { PetsScreen(p, {}, {}, show = p.pets.keys.first { it != 10 }) }
    @Test fun road() = shot("4-road") { RoadScreen(p, {}) }
    @Test fun match() = shot("5-match") { val n = 70; MatchScreen(MatchLevel.of(n), Look.sweets(0, n), Look.backdrop(Tent.CARAMEL, 0, n), "Карамельная лавка", "Номер $n", helper, { false }, {}, end) }
    @Test fun match2() = shot("5b-match") { val n = 130; MatchScreen(MatchLevel.of(n), Look.sweets(1, n), Look.backdrop(Tent.CARAMEL, 1, n), "Карамельная лавка", "Номер $n", helper, { false }, {}, end) }
    @Test fun pins() = shot("5c-pins") {
        androidx.compose.foundation.layout.Column {
            for (set in 0..2) androidx.compose.foundation.layout.Row {
                for (c in 0..5) app.nightfair.ui.play.SweetPiece(app.nightfair.game.match.Piece(c, c, if (c % 2 == 0) app.nightfair.game.match.Kind.LINE_H else app.nightfair.game.match.Kind.LINE_V), androidx.compose.ui.unit.Dp(if (set == 2) 64f else 46f), Look.sweets(set, 1))
            }
        }
    }
    @Test fun gallery() = shot("6-gallery") { val n = 45; GalleryScreen(GalleryLevel.of(n), Look.lanterns(0, n), Look.backdrop(Tent.GALLERY, 0, n), "Тир", "Номер $n", helper, { false }, {}, end) }
    @Test fun gallery2() = shot("6b-gallery") { val n = 110; GalleryScreen(GalleryLevel.of(n), Look.lanterns(2, n), Look.backdrop(Tent.GALLERY, 2, n), "Тир", "Номер $n", helper, { false }, {}, end) }
    @Test fun balloons() = shot("7-balloons") { val n = 60; BalloonScreen(BalloonLevel.of(n), Look.backdrop(Tent.BALLOONS, 0, n), "Воздушные шары", "Номер $n", helper, { false }, {}, end) }
    @Test fun mirrors() = shot("8-mirrors") { val n = 40; MirrorScreen(MirrorLevel.of(n), Look.hall(0, n), Look.backdrop(Tent.MIRRORS, 0, n), "Кривые зеркала", "Номер $n", 5, helper, { false }, {}, end) }
    @Test fun mirrors2() = shot("8b-mirrors") { val n = 120; MirrorScreen(MirrorLevel.of(n), Look.hall(1, n), Look.backdrop(Tent.MIRRORS, 1, n), "Кривые зеркала", "Номер $n", 5, helper, { false }, {}, end) }
    @Test fun garlands() = shot("10-garlands") { val n = 70; app.nightfair.ui.play.GarlandScreen(app.nightfair.game.garlands.GarlandLevel.of(n), Look.backdrop(Tent.GARLANDS, 0, n), "Гирлянды", "Номер $n", helper, { false }, {}, end) { g -> for (i in 0 until g.level.size / 2) g.wires[i] = g.level.solved[i] } }
    @Test fun garlands2() = shot("10b-garlands") { val n = 150; app.nightfair.ui.play.GarlandScreen(app.nightfair.game.garlands.GarlandLevel.of(n), Look.backdrop(Tent.GARLANDS, 1, n), "Гирлянды", "Номер $n", helper, { false }, {}, end) }
    @Test fun flags() = shot("12-flags") { val n = 70; app.nightfair.ui.play.FlagScreen(app.nightfair.game.flags.FlagLevel.of(n), Look.backdrop(Tent.FLAGS, 0, n), "Флаги", "Номер $n", helper, { false }, {}, end) { g -> for (c in 0 until g.level.colours - 2) { val p = g.level.solution[c]; g.begin(p[0]); p.drop(1).forEach { g.extend(c, it) } }; val p = g.level.solution.last(); g.begin(p[0]); p.drop(1).take(p.size / 2).forEach { g.extend(g.level.colours - 1, it) } } }
    @Test fun wagons() = shot("9-wagons") { val n = 50; WagonScreen(WagonLevel.of(n), Look.wagon(0, n), Look.backdrop(Tent.WAGONS, 0, n), "Фургоны", "Номер $n", helper, { false }, {}, end) }
}
