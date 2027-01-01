/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings.Global
import android.service.quicksettings.TileService
import com.android.forge.core.AnimationSpeed
import com.android.forge.core.AppWatcher
import com.android.forge.core.BootMemory
import com.android.forge.core.Engine
import com.android.forge.core.Profile
import com.android.forge.data.SettingsStore
import com.android.forge.hardware.Chip
import com.android.forge.hardware.Monitor
import com.android.forge.hardware.Nodes
import com.android.forge.hardware.RefreshRate
import com.android.forge.hardware.SpeakerCleaner
import com.android.forge.hardware.TouchPanel
import com.android.forge.hardware.TouchTuning
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ForgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Forge.init(this)
    }
}

/**
 * App-wide objects. The process is persistent: it keeps the profile applied.
 */
object Forge {
    /**
     * @param byApp Whether the open app chose the profile, and not the user
     */
    data class Active(val profile: Profile, val byApp: Boolean)

    private data class Extras(val refreshRate: Int?, val touch: TouchTuning?, val wakes: Int)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settings: SettingsStore
        private set
    lateinit var chip: Chip
        private set
    lateinit var monitor: Monitor
        private set
    lateinit var refreshRate: RefreshRate
        private set
    lateinit var cleaner: SpeakerCleaner
        private set
    lateinit var active: StateFlow<Active>
        private set

    /** Other apps can ask the provider before [init] is through. */
    val ready get() = ::active.isInitialized

    private val _refused = MutableStateFlow(false)

    /** The kernel, or SELinux, didn't take something. */
    val refused = _refused.asStateFlow()

    private val booted = MutableStateFlow(false)
    private val screenOn = MutableStateFlow(true)

    /** The touch controller forgets the game mode when the screen goes off. */
    private val wakes = MutableStateFlow(0)

    private lateinit var memory: BootPreference

    fun init(app: Application) {
        val nodes = Nodes(root(app))
        settings = SettingsStore(app, scope)
        chip = Chip(nodes)
        monitor = Monitor(nodes)
        refreshRate = RefreshRate(app)
        cleaner = SpeakerCleaner(app, scope)
        memory = BootPreference(app)
        val watcher = AppWatcher()

        val rule = combine(settings.values, watcher.app, screenOn) { values, open, on ->
            if (on) values.rules[open] else null
        }.distinctUntilChanged()

        active = combine(settings.values, rule) { values, chosen ->
            Active(chosen?.profile ?: values.profile, chosen?.profile != null)
        }.stateIn(
            scope,
            SharingStarted.Eagerly,
            Active(settings.values.value.profile, false),
        )

        watchScreen(app, watcher)

        // Without rules there's no need to know which app is open
        scope.launch {
            settings.values.map { it.rules.isNotEmpty() }.distinctUntilChanged()
                .collect { watcher.setEnabled(it) }
        }

        scope.launch(Dispatchers.IO) {
            booted.first { it }
            val engine = Engine(chip, memory)
            combine(settings.values, active, screenOn) { values, active, on ->
                values.setup(active.profile) to on
            }.distinctUntilChanged().collectLatest { (setup, on) ->
                // A slider or a quick change between apps needn't write every step
                delay(150)
                _refused.value = !engine.apply(setup)
                while (on && !setup.isStock) {
                    delay(10_000)
                    engine.keep(setup)
                }
            }
        }

        scope.launch(Dispatchers.IO) { AnimationSpeed.init(app) }

        val panel = TouchPanel()
        scope.launch(Dispatchers.IO) {
            booted.first { it }
            var game = false
            combine(settings.values, rule, wakes) { values, chosen, wakes ->
                Extras(chosen?.refreshRate, values.touch.takeIf { chosen?.gameTouch == true }, wakes)
            }.distinctUntilChanged().collect { extras ->
                refreshRate.apply(extras.refreshRate)
                if (extras.touch != null || game) panel.apply(extras.touch)
                game = extras.touch != null
            }
        }

        // The quick settings tile follows
        scope.launch {
            active.drop(1).collect {
                runCatching {
                    TileService.requestListeningState(
                        app, ComponentName(app, ForgeTileService::class.java),
                    )
                }
            }
        }

        // The process may have started again after the boot, there's no broadcast to wait for then
        scope.launch {
            delay(maxOf(0, 180_000 - SystemClock.elapsedRealtime()))
            onBooted()
        }
    }

    /** The scripts of the ROM still set the clocks for a while after the boot. */
    fun onBootCompleted() {
        scope.launch {
            delay(20_000)
            onBooted()
        }
    }

    private fun onBooted() {
        if (booted.value) return
        if (memory.isNewBoot && !settings.values.value.keepAfterBoot) {
            settings.update { copy(profile = Profile.BALANCED) }
        }
        memory.start()
        booted.value = true
    }

    private fun watchScreen(app: Application, watcher: AppWatcher) {
        screenOn.value = app.getSystemService(PowerManager::class.java).isInteractive
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val on = intent.action == Intent.ACTION_SCREEN_ON
                screenOn.value = on
                if (on) {
                    wakes.value++
                    watcher.refresh()
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        app.registerReceiver(receiver, filter)
    }

    /** A made-up chip, to look at the app on an emulator. Never in the ROM. */
    private fun root(app: Application): File {
        val debuggable = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!debuggable) return File("/")
        return runCatching {
            Class.forName("com.android.forge.Demo")
                .getMethod("make", File::class.java)
                .invoke(null, app.filesDir) as File
        }.getOrDefault(File("/"))
    }

    /**
     * In the preferences, next to the number of the boot it's from.
     */
    private class BootPreference(context: Context) : BootMemory {
        private val prefs = context.getSharedPreferences("boot", Context.MODE_PRIVATE)
        private val boot = Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0)

        val isNewBoot get() = prefs.getInt("number", -1) != boot

        fun start() {
            if (isNewBoot) prefs.edit().clear().putInt("number", boot).commit()
        }

        override var text: String?
            get() = prefs.getString("stock", null)
            set(value) {
                prefs.edit().putString("stock", value).commit()
            }
    }
}
