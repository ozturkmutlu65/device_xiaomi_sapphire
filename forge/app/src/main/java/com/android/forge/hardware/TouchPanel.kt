/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

import android.annotation.SuppressLint
import android.util.Log

/**
 * How the panel answers in games. Each goes from 0 to its maximum in the driver.
 */
data class TouchTuning(val sensitivity: Int = 3, val following: Int = 3, val edges: Int = 1) {
    companion object {
        val SENSITIVITY = 0..4
        val FOLLOWING = 0..4
        val EDGES = 0..3
    }
}

/**
 * Xiaomi's touch HAL (vendor.xiaomi.hw.touchfeature@1.0). The hwbinder classes aren't in the
 * public SDK, so they're looked up by name.
 */
@SuppressLint("PrivateApi", "BlockedPrivateApi", "SoonBlockedPrivateApi")
class TouchPanel {
    /** @param tuning Null for the normal, non-game mode */
    fun apply(tuning: TouchTuning?): Boolean = runCatching {
        if (tuning != null) {
            // The driver passes the others to the panel only in the game mode
            set(GAME_MODE, 1)
            set(ACTIVE, 1)
            set(SENSITIVITY, tuning.sensitivity)
            set(FOLLOWING, tuning.following)
            set(EDGES, tuning.edges)
        } else {
            // The defaults of the driver
            set(ACTIVE, 0)
            set(SENSITIVITY, 2)
            set(FOLLOWING, 2)
            set(EDGES, 2)
            set(GAME_MODE, 0)
        }
    }.onFailure { Log.w(TAG, "The touch HAL doesn't answer", it) }.isSuccess

    private fun set(mode: Int, value: Int) {
        val service = Class.forName("android.os.HwBinder")
            .getMethod("getService", String::class.java, String::class.java)
            .invoke(null, INTERFACE, "default") ?: error("No service")
        val parcel = Class.forName("android.os.HwParcel")
        val int = Int::class.javaPrimitiveType!!
        val request = parcel.getConstructor().newInstance()
        val reply = parcel.getConstructor().newInstance()
        try {
            parcel.getMethod("writeInterfaceToken", String::class.java).invoke(request, INTERFACE)
            for (argument in listOf(0, mode, value)) {
                parcel.getMethod("writeInt32", int).invoke(request, argument)
            }
            Class.forName("android.os.IHwBinder")
                .getMethod("transact", int, parcel, parcel, int)
                .invoke(service, SET_MODE_VALUE, request, reply, 0)
            parcel.getMethod("verifySuccess").invoke(reply)
            parcel.getMethod("releaseTemporaryStorage").invoke(request)
        } finally {
            parcel.getMethod("release").invoke(reply)
            parcel.getMethod("release").invoke(request)
        }
    }

    private companion object {
        const val TAG = "Forge"
        const val INTERFACE = "vendor.xiaomi.hw.touchfeature@1.0::ITouchFeature"

        /**
         * The number of setModeValue in the library on the phone. The .hal in hardware/xiaomi
         * lists the methods in another order, there it would be 8.
         */
        const val SET_MODE_VALUE = 1

        // enum MODE_TYPE in xiaomi_touch.h
        const val GAME_MODE = 0
        const val ACTIVE = 1
        const val SENSITIVITY = 2
        const val FOLLOWING = 3
        const val EDGES = 7
    }
}
