/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

/**
 * The part of the chip that has a clock of its own.
 */
enum class Block(val dir: String) {
    /** The four Cortex-A53 */
    LITTLE("sys/devices/system/cpu/cpufreq/policy0"),

    /** The four Cortex-A73 */
    BIG("sys/devices/system/cpu/cpufreq/policy4"),

    GPU("sys/class/kgsl/kgsl-3d0"),
}

/**
 * What a [Block] can do. Frequencies are in kHz, from the lowest.
 */
data class Abilities(val frequencies: List<Int>, val governors: List<String>) {
    /** The frequency of the kernel that is the closest to [wanted]. */
    fun nearest(wanted: Int): Int = frequencies.minBy { kotlin.math.abs(it.toLong() - wanted) }
}

/**
 * How a [Block] runs. Null leaves that part as the ROM has it.
 */
data class Limits(val min: Int? = null, val max: Int? = null, val governor: String? = null) {
    val isStock get() = this == Limits()
}

/**
 * Reads and sets the clocks of the CPU and the GPU.
 */
class Chip(private val nodes: Nodes) {
    fun abilities(block: Block): Abilities? {
        val frequencies = frequencies(block)
        if (frequencies.isEmpty()) return null
        val governors = when (block) {
            Block.GPU -> nodes.list("${block.dir}/devfreq/available_governors")
            else -> nodes.list("${block.dir}/scaling_available_governors")
        }
        return Abilities(frequencies, governors.filter { it !in UNUSABLE }.sorted())
    }

    private fun frequencies(block: Block): List<Int> = when (block) {
        Block.GPU -> gpuLevels().filter { it > 0 }
        else -> nodes.list("${block.dir}/scaling_available_frequencies")
            .plus(nodes.list("${block.dir}/scaling_boost_frequencies"))
            .mapNotNull { it.toIntOrNull() }
    }.distinct().sorted()

    /** By power level, so from the highest. */
    private fun gpuLevels(): List<Int> =
        nodes.list("${Block.GPU.dir}/gpu_available_frequencies")
            .mapNotNull { it.toLongOrNull() }
            .map { (it / 1000).toInt() }

    /** How it runs now. */
    fun current(block: Block): Limits = when (block) {
        Block.GPU -> {
            val levels = gpuLevels()
            Limits(
                min = nodes.int("${block.dir}/min_pwrlevel")?.let { levels.getOrNull(it) },
                max = nodes.int("${block.dir}/max_pwrlevel")?.let { levels.getOrNull(it) },
                governor = nodes.read("${block.dir}/devfreq/governor"),
            )
        }

        // The kernel lowers scaling_max_freq while the phone is hot, that isn't what the ROM set
        else -> Limits(
            min = nodes.int("${block.dir}/scaling_min_freq"),
            max = nodes.int("${block.dir}/cpuinfo_max_freq"),
            governor = nodes.read("${block.dir}/scaling_governor"),
        )
    }

    /** @return Whether the kernel took all of it */
    fun apply(block: Block, limits: Limits): Boolean = when (block) {
        Block.GPU -> applyGpu(limits)
        else -> {
            var done = true
            limits.governor?.let { done = nodes.write("${block.dir}/scaling_governor", it) }
            limits.max?.let { done = nodes.write("${block.dir}/scaling_max_freq", it) && done }
            limits.min?.let { done = nodes.write("${block.dir}/scaling_min_freq", it) && done }
            done
        }
    }

    private fun applyGpu(limits: Limits): Boolean {
        val dir = Block.GPU.dir
        val levels = gpuLevels()
        val max = limits.max?.let { levels.indexOf(it) }?.takeIf { it >= 0 }
        val min = limits.min?.let { levels.indexOf(it) }?.takeIf { it >= 0 }
        var done = true
        limits.governor?.let {
            // Setting it again restarts it
            if (nodes.read("$dir/devfreq/governor") != it) {
                done = nodes.write("$dir/devfreq/governor", it)
            }
        }
        // The kernel doesn't let the maximum go below the minimum, so that has to make room first
        if (max != null) {
            val lowest = levels.indexOfLast { it > 0 }
            if ((nodes.int("$dir/min_pwrlevel") ?: lowest) < max) {
                nodes.write("$dir/min_pwrlevel", min ?: lowest)
            }
            done = nodes.write("$dir/max_pwrlevel", max) && done
        }
        min?.let { done = nodes.write("$dir/min_pwrlevel", it) && done }
        return done
    }

    /** Which heat limits the phone keeps, see thermal-map.conf in the vendor. */
    fun setHeat(heat: Heat): Boolean = nodes.write(SCONFIG, heat.id)

    fun heat(): Heat? = nodes.int(SCONFIG)?.let { id -> Heat.entries.find { it.id == id } }

    private companion object {
        const val SCONFIG = "sys/class/thermal/thermal_message/sconfig"

        /** They don't follow the load, or belong to something else */
        val UNUSABLE = setOf("userspace", "gpubw_mon", "passive")
    }
}

/**
 * The heat limits that Xiaomi made. "No limits" is left out on purpose.
 */
enum class Heat(val id: Int) { NORMAL(0), GAME(9) }
