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
        SettingsRepo.init(this)
        com.akira.island.data.ExtrasRepo.init(this)
        com.akira.island.service.StepRepo.start(this, IslandBus.scope)
        Lang.init(this)
        // The keyboard builds its dictionary engine (SQLite + corpus files) in IME onCreate on the MAIN thread. Doing it
        // here, on a background thread shortly after start, means switching to the Hoisly keyboard no longer freezes.
        Thread({
            runCatching {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                Thread.sleep(4_000)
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
