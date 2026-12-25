package com.akira.island

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.akira.island.core.IslandBus
import com.akira.island.core.Lang
import com.akira.island.data.SettingsRepo
import com.akira.island.ui.SetTimerActivity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Keep the last crash in Android/data/<package>/files/hiosly-crash.txt, then let Android handle it as usual.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                java.io.File(getExternalFilesDir(null), "hiosly-crash.txt")
                    .writeText("${java.util.Date()}\n${thread.name}\n${error.stackTraceToString()}")
            }
            previous?.uncaughtException(thread, error)
        }
        com.hoisly.launcher.ui.icon.LabelColor.load(this)
        com.hoisly.launcher.ui.theme.HoislyTypefaces.init(this)
        org.iosclone.keyboard.view.HoislyKbFonts.init(this)
        com.hoisly.launcher.controlcenter.A11yKeeper.ensure(this)
        SettingsRepo.init(this)
        com.akira.island.data.ExtrasRepo.init(this)
        com.akira.island.service.StepRepo.start(this, IslandBus.scope)
        Lang.init(this)
        // The keyboard builds its dictionary engine (SQLite + corpus files) in IME onCreate on the MAIN thread. Doing it
        // here, on a background thread shortly after start, means switching to the Hoisly keyboard no longer freezes.
        // Parsing the ~16 MB dictionary files floods the heap. Right after an update/cold start that competed with the
        // launcher (blank screens, ANR, wallpaper bitmap failing to load). So: only when the Hoisly keyboard is actually
        // enabled (otherwise it loads lazily when the IME starts), and only after the launcher has settled.
        val kbEnabled = runCatching {
            android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ENABLED_INPUT_METHODS)
                ?.contains(packageName) == true
        }.getOrDefault(false)
        if (kbEnabled) Thread({
            runCatching {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LOWEST)
                Thread.sleep(20_000)
                org.iosclone.keyboard.dictionary.DictionaryEngine.shared(this)
            }
        }, "kb-warmup").start()
        // «Таймер от помощника»: выключено — остров не предлагается в списке, когда просят поставить таймер
        IslandBus.scope.launch {
            SettingsRepo.state.map { it.timerFromAssistant }.distinctUntilChanged().collect { on ->
                runCatching {
                    packageManager.setComponentEnabledSetting(
                        ComponentName(this@IslandApp, SetTimerActivity::class.java),
                        if (on) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
    }
}
