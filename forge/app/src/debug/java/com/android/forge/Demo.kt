/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge

import java.io.File

/**
 * The files that the kernel of the phone has, with the numbers of a Snapdragon 685.
 */
object Demo {
    @JvmStatic
    fun make(files: File): File {
        val root = File(files, "demo")
        for ((path, text) in NODES) {
            File(root, path).apply { parentFile!!.mkdirs() }.writeText(text + "\n")
        }
        return root
    }

    private const val CPU = "sys/devices/system/cpu/cpufreq"
    private const val GPU = "sys/class/kgsl/kgsl-3d0"
    private const val GOVERNORS = "walt conservative powersave performance schedutil userspace"

    val NODES = mapOf(
        "$CPU/policy0/scaling_available_frequencies" to
            "300000 691200 940800 1190400 1516800 1804800 1900800",
        "$CPU/policy0/scaling_available_governors" to GOVERNORS,
        "$CPU/policy0/scaling_governor" to "walt",
        "$CPU/policy0/scaling_min_freq" to "691200",
        "$CPU/policy0/scaling_max_freq" to "1900800",
        "$CPU/policy0/cpuinfo_max_freq" to "1900800",
        "$CPU/policy0/scaling_cur_freq" to "1190400",
        "$CPU/policy4/scaling_available_frequencies" to
            "300000 806400 1056000 1344000 1766400 2208000 2400000 2592000 2803200",
        "$CPU/policy4/scaling_available_governors" to GOVERNORS,
        "$CPU/policy4/scaling_governor" to "walt",
        "$CPU/policy4/scaling_min_freq" to "1056000",
        "$CPU/policy4/scaling_max_freq" to "2803200",
        "$CPU/policy4/cpuinfo_max_freq" to "2803200",
        "$CPU/policy4/scaling_cur_freq" to "1766400",
        "$GPU/gpu_available_frequencies" to
            "1260000000 1114800000 1025000000 785000000 600000000 465000000 320000000 ",
        "$GPU/devfreq/available_governors" to
            "gpubw_mon msm-adreno-tz powersave performance userspace",
        "$GPU/devfreq/governor" to "msm-adreno-tz",
        "$GPU/min_pwrlevel" to "6",
        "$GPU/max_pwrlevel" to "0",
        "$GPU/clock_mhz" to "465",
        "$GPU/gpu_busy_percentage" to "34 %",
        "sys/class/thermal/thermal_message/sconfig" to "0",
        "sys/class/thermal/thermal_zone0/type" to "quiet-therm-usr",
        "sys/class/thermal/thermal_zone0/temp" to "36400",
    )
}
