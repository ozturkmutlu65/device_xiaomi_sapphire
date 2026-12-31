/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.core

import android.annotation.SuppressLint
import android.content.ComponentName
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.Parcel
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Knows which app is open. The system tells it when something changes, so it costs nothing while
 * the same app stays open.
 *
 * The classes aren't in the public SDK. The ROM signs the app with the platform key, so it may use
 * them; they're looked up by name so that it also builds with Gradle.
 */
@SuppressLint("PrivateApi", "BlockedPrivateApi", "SoonBlockedPrivateApi")
class AppWatcher {
    private val handler = Handler(Looper.getMainLooper())
    private val look = Runnable { _app.value = focused() }
    private var registered = false

    private val _app = MutableStateFlow<String?>(null)

    /** The package of the open app. */
    val app = _app.asStateFlow()

    private val manager: Any by lazy {
        Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null)!!
    }

    /** Not the class of [manager] itself, that one is private. */
    private val calls by lazy { Class.forName("android.app.IActivityTaskManager") }

    /**
     * Stands in for an ITaskStackListener. Which call it is doesn't matter, any of them can mean
     * that another app is in front.
     */
    private val listener by lazy {
        val binder = object : Binder() {
            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                if (code !in IBinder.FIRST_CALL_TRANSACTION..IBinder.LAST_CALL_TRANSACTION) {
                    return super.onTransact(code, data, reply, flags)
                }
                refresh()
                return true
            }
        }
        Class.forName("android.app.ITaskStackListener\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder) as IInterface
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled == registered) return
        runCatching {
            calls.getMethod(
                if (enabled) "registerTaskStackListener" else "unregisterTaskStackListener",
                Class.forName("android.app.ITaskStackListener"),
            ).invoke(manager, listener)
            registered = enabled
        }.onFailure { Log.w("Forge", "Can't watch the open app", it) }
        if (enabled) refresh() else _app.value = null
    }

    /** Several calls come at once when an app opens. */
    fun refresh() {
        handler.removeCallbacks(look)
        handler.postDelayed(look, 200)
    }

    private fun focused(): String? = runCatching {
        val task = calls.getMethod("getFocusedRootTaskInfo").invoke(manager)
        val top = task?.javaClass?.getField("topActivity")?.get(task) as ComponentName?
        top?.packageName
    }.getOrNull()
}
