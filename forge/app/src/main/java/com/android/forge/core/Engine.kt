/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.core

import com.android.forge.hardware.Abilities
import com.android.forge.hardware.Block
import com.android.forge.hardware.Chip
import com.android.forge.hardware.Limits
import org.json.JSONObject

/**
 * Remembers something until the next restart of the phone.
 */
interface BootMemory {
    var text: String?
}

/**
 * Brings a [Setup] to the chip, and back to how the ROM had it.
 *
 * Until a profile first changes something, nothing is written at all: the balanced profile is
 * the ROM itself and not a copy of it. Not thread safe, one worker owns it.
 */
class Engine(private val chip: Chip, private val memory: BootMemory) {
    private val abilities: Map<Block, Abilities> by lazy {
        Block.entries.mapNotNull { block -> chip.abilities(block)?.let { block to it } }.toMap()
    }

    /** What the ROM set, from before the first change. */
    private var stock: Map<Block, Limits>? = memory.text?.let { read(it) }

    /** @return Whether the kernel took everything */
    fun apply(setup: Setup): Boolean {
        if (stock == null) {
            if (setup.isStock) return true
            stock = measure().also { memory.text = write(it) }
        }
        var done = true
        for ((block, able) in abilities) {
            done = chip.apply(block, resolve(setup[block], stock?.get(block), able)) && done
        }
        if (chip.heat().let { it != null && it != setup.heat }) {
            done = chip.setHeat(setup.heat) && done
        }
        return done
    }

    /**
     * Qualcomm's perf service writes the same GPU nodes while it boosts, and leaves its own
     * values there after. The CPU has separate requests for each, there nothing gets lost.
     */
    fun keep(setup: Setup) {
        val able = abilities[Block.GPU] ?: return
        if (stock == null || setup[Block.GPU].isStock) return
        val wanted = resolve(setup[Block.GPU], stock?.get(Block.GPU), able)
        if (chip.current(Block.GPU) != wanted) chip.apply(Block.GPU, wanted)
    }

    /** A boost may be on at the moment, so the lowest minimum of a few looks counts. */
    private fun measure(): Map<Block, Limits> = abilities.mapValues { (block, _) ->
        val looks = List(5) { i ->
            if (i > 0) Thread.sleep(150)
            chip.current(block)
        }
        looks.last().copy(
            min = looks.mapNotNull { it.min }.minOrNull(),
            max = looks.mapNotNull { it.max }.maxOrNull(),
        )
    }

    companion object {
        /** Fits [wanted] to what the chip has, with [stock] for the parts it leaves open. */
        fun resolve(wanted: Limits, stock: Limits?, able: Abilities): Limits {
            val max = able.nearest(wanted.max ?: stock?.max ?: able.frequencies.last())
            val min = able.nearest(wanted.min ?: stock?.min ?: able.frequencies.first())
            return Limits(
                // Whichever the user set wins, the other makes room
                min = if (wanted.min == null || wanted.max != null) minOf(min, max) else min,
                max = maxOf(max, if (wanted.max == null) min else max),
                governor = wanted.governor?.takeIf { it in able.governors } ?: stock?.governor,
            )
        }

        private fun write(stock: Map<Block, Limits>): String = JSONObject().also { json ->
            for ((block, limits) in stock) {
                json.put(
                    block.name,
                    JSONObject()
                        .putOpt("min", limits.min)
                        .putOpt("max", limits.max)
                        .putOpt("governor", limits.governor),
                )
            }
        }.toString()

        private fun read(text: String): Map<Block, Limits>? = runCatching {
            val json = JSONObject(text)
            Block.entries.filter { json.has(it.name) }.associateWith { block ->
                val limits = json.getJSONObject(block.name)
                Limits(
                    min = if (limits.has("min")) limits.getInt("min") else null,
                    max = if (limits.has("max")) limits.getInt("max") else null,
                    governor = limits.optString("governor").ifEmpty { null },
                )
            }
        }.getOrNull()
    }
}
