package app.naseem

import app.naseem.data.QuranRepo
import app.naseem.data.Reciters
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.naseem.core.Place
import app.naseem.data.SettingsRepo
import app.naseem.data.UserSettings
import app.naseem.location.Locator
import app.naseem.notify.Adhan
import app.naseem.player.AyahPlayer
import app.naseem.widget.WidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppVm(app: Application) : AndroidViewModel(app) {
    val repo = SettingsRepo(app)

    /** One player for the whole app, so recitation continues while you move between screens. */
    val player = AyahPlayer()

    /** Reciters from Quran.com (starts with the default so the UI is never empty). */
    val reciters = kotlinx.coroutines.flow.MutableStateFlow(listOf(Reciters.default))

    /** null until the first read from disk. */
    val settings: StateFlow<UserSettings?> = repo.flow.map<UserSettings, UserSettings?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // the player needs surah names and ayah counts to carry on into the next surah
        viewModelScope.launch {
            val l = runCatching { QuranRepo(app).surahs() }.getOrNull()
            if (l != null) player.surahInfo = { n -> l.getOrNull(n - 1)?.let { it.english to it.ayahs } }
        }
        viewModelScope.launch { reciters.value = runCatching { Reciters.list(app) }.getOrDefault(reciters.value) }
        // Anything that changes prayer times or how a widget looks reschedules reminders and refreshes widgets.
        viewModelScope.launch {
            repo.flow
                .map { listOf(it.place, it.method, it.hanafi, it.highLat, it.adjust, it.notify, it.theme, it.accent, it.amoled, it.accentHue, it.use24, it.hijriOffset, it.suhoorDuas, it.iftarDuas) }
                .distinctUntilChanged()
                .collect {
                    runCatching { Adhan.reschedule(getApplication()) }
                    runCatching { WidgetUpdater.updateAll(getApplication()) }
                }
        }
    }

    fun edit(block: (MutablePreferences) -> Unit) {
        viewModelScope.launch { repo.update(block) }
    }

    fun setPlace(p: Place) {
        viewModelScope.launch { repo.setPlace(p) }
    }

    /** Uses the device position (permission must already be granted). Returns an error message or null. */
    fun useDeviceLocation(ctx: Context, done: (String?) -> Unit) {
        viewModelScope.launch {
            val fix = runCatching { Locator.fix(ctx) }.getOrNull()
            if (fix == null) {
                done("Could not get a location fix. Check that location is on, or search for your city.")
            } else {
                repo.setPlace(Locator.placeFromFix(ctx, fix))
                done(null)
            }
        }
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
