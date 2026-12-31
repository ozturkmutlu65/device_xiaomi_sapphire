/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * What the chip does at the moment. Frequencies are in kHz.
 *
 * @param gpuLoad In percent
 * @param heat In °C
 */
data class Reading(
    val little: Int? = null,
    val big: Int? = null,
    val gpu: Int? = null,
    val gpuLoad: Int? = null,
    val heat: Float? = null,
) {
    fun frequency(block: Block) = when (block) {
        Block.LITTLE -> little
        Block.BIG -> big
        Block.GPU -> gpu
    }
}

/**
 * Watches the chip. It reads only while somebody looks.
 */
class Monitor(private val nodes: Nodes) {
    private val heatZone by lazy { findHeatZone() }

    val readings: Flow<Reading> = flow {
        while (true) {
            emit(read())
            delay(1000)
        }
    }.flowOn(Dispatchers.IO)

    fun read() = Reading(
        little = nodes.int("${Block.LITTLE.dir}/scaling_cur_freq"),
        big = nodes.int("${Block.BIG.dir}/scaling_cur_freq"),
        gpu = nodes.int("${Block.GPU.dir}/clock_mhz")?.let { it * 1000 },
        gpuLoad = nodes.list("${Block.GPU.dir}/gpu_busy_percentage").firstOrNull()?.toIntOrNull(),
        heat = heatZone?.let { nodes.int("$it/temp") }?.let { it / 1000f },
    )

    /** The sensor on the board that Xiaomi's heat limits go by, or else one next to the chip. */
    private fun findHeatZone(): String? {
        val zones = (0 until 100).mapNotNull { i ->
            val zone = "sys/class/thermal/thermal_zone$i"
            nodes.read("$zone/type")?.let { it to zone }
        }
        return SENSORS.firstNotNullOfOrNull { name ->
            zones.find { (type, zone) ->
                type.startsWith(name) && (nodes.int("$zone/temp") ?: 0) in 1_000..120_000
            }?.second
        }
    }

    private companion object {
        val SENSORS = listOf("quiet-therm", "pa-therm0", "xo-therm", "cpuss", "cpu", "battery")
    }
}
