/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.hardware.Block
import com.android.forge.ui.theme.ForgeTheme
import com.android.forge.ui.theme.isDark

enum class Page { HOME, LITTLE, BIG, GPU, APPS, TOUCH, CLEANER, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val settings by Forge.settings.values.collectAsStateWithLifecycle()
            val dark = settings.isDark()

            LaunchedEffect(dark) {
                val style = when (dark) {
                    true -> SystemBarStyle.dark(Color.TRANSPARENT)
                    false -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            ForgeTheme(settings) {
                var page by rememberSaveable { mutableStateOf(Page.HOME) }
                val home = { page = Page.HOME }
                BackHandler(enabled = page != Page.HOME, onBack = home)
                // Keeps the place in the list of a page while another one is open
                val states = rememberSaveableStateHolder()
                AnimatedContent(targetState = page, label = "page") { target ->
                    states.SaveableStateProvider(target) {
                        when (target) {
                            Page.HOME -> HomeScreen(onBack = { finish() }, onOpen = { page = it })
                            Page.LITTLE -> BlockScreen(Block.LITTLE, onBack = home)
                            Page.BIG -> BlockScreen(Block.BIG, onBack = home)
                            Page.GPU -> BlockScreen(Block.GPU, onBack = home)
                            Page.TOUCH -> TouchScreen(onBack = home)
                            Page.CLEANER -> CleanerScreen(onBack = home)
                            Page.APPS -> AppsScreen(onBack = home)
                            Page.SETTINGS -> SettingsScreen(onBack = home)
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Nobody would know how to make the noise stop
        Forge.cleaner.stop()
    }
}
