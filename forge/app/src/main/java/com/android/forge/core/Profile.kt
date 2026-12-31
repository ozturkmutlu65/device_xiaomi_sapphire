/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.core

import com.android.forge.hardware.Block
import com.android.forge.hardware.Heat
import com.android.forge.hardware.Limits

/**
 * How the whole chip runs.
 */
data class Setup(val limits: Map<Block, Limits> = mapOf(), val heat: Heat = Heat.NORMAL) {
    operator fun get(block: Block): Limits = limits[block] ?: Limits()

    fun with(block: Block, limits: Limits) = copy(limits = this.limits + (block to limits))

    val isStock get() = heat == Heat.NORMAL && limits.values.all { it.isStock }
}

/**
 * @param setup Null when the user makes it
 */
enum class Profile(val setup: Setup?) {
    /** As the ROM has it */
    BALANCED(Setup()),

    /** Leaves out the highest steps, which take by far the most power for what they give */
    BATTERY(
        Setup(
            mapOf(
                Block.LITTLE to Limits(max = 1_516_800),
                Block.BIG to Limits(max = 1_766_400),
                Block.GPU to Limits(max = 600_000),
            ),
        ),
    ),

    /** Doesn't fall to the lowest steps, and slows down later when it gets warm */
    PERFORMANCE(
        Setup(
            mapOf(
                Block.LITTLE to Limits(min = 1_190_400),
                Block.BIG to Limits(min = 1_344_000),
                Block.GPU to Limits(min = 465_000),
            ),
            heat = Heat.GAME,
        ),
    ),

    CUSTOM(null);

    fun next() = entries[(ordinal + 1) % entries.size]
}

/**
 * What an app gets while it's open. Null leaves it as it is.
 */
data class Rule(
    val profile: Profile? = null,
    val refreshRate: Int? = null,
    val gameTouch: Boolean = false,
) {
    val isEmpty get() = this == Rule()
}
