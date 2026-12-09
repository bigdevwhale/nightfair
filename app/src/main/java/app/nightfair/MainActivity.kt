package app.nightfair

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import app.nightfair.data.Lang
import app.nightfair.data.Store
import app.nightfair.ui.FairTheme
import app.nightfair.ui.Root

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEMO && BuildConfig.DEMO_LANG.isNotEmpty() && AppCompatDelegate.getApplicationLocales().toLanguageTags() != BuildConfig.DEMO_LANG) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(BuildConfig.DEMO_LANG)); return
        }
        Lang.ru = resources.configuration.locales[0].language == "ru"
        enableEdgeToEdge()
        val store = Store(applicationContext)
        if (BuildConfig.DEMO) kotlinx.coroutines.runBlocking { app.nightfair.data.Demo.seed(store) }
        // `adb shell am start -n … --es open caramel|play:gallery|pets|road|settings` opens a page directly
        val open = intent.getStringExtra("open")
        setContent { FairTheme { Root(store, open) } }
    }
}

/** Switches the app language: "" follows the phone, "ru" or "en" pins it. The activity restarts in the new language. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
