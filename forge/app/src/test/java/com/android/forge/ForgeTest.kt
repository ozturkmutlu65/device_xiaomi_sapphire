/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge

import com.android.forge.core.BootMemory
import com.android.forge.core.Engine
import com.android.forge.core.Profile
import com.android.forge.core.Rule
import com.android.forge.core.Setup
import com.android.forge.data.Settings
import com.android.forge.hardware.Block
import com.android.forge.hardware.Chip
import com.android.forge.hardware.Heat
import com.android.forge.hardware.Limits
import com.android.forge.hardware.Monitor
import com.android.forge.hardware.Nodes
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule as TestRule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ForgeTest {
    @get:TestRule
    val folder = TemporaryFolder()

    private lateinit var root: File
    private lateinit var chip: Chip
    private val memory = object : BootMemory {
        override var text: String? = null
    }

    @Before
    fun setUp() {
        root = Demo.make(folder.root)
        chip = Chip(Nodes(root))
    }

    private fun node(path: String) = File(root, path).readText().trim()
    private fun cpu(policy: Int, name: String) =
        node("sys/devices/system/cpu/cpufreq/policy$policy/$name")
    private fun gpu(name: String) = node("sys/class/kgsl/kgsl-3d0/$name")

    @Test
    fun readsWhatTheChipCan() {
        val gpu = chip.abilities(Block.GPU)!!
        assertEquals(320_000, gpu.frequencies.first())
        assertEquals(1_260_000, gpu.frequencies.last())
        assertEquals(listOf("msm-adreno-tz", "performance", "powersave"), gpu.governors)
        assertFalse("userspace" in chip.abilities(Block.BIG)!!.governors)
    }

    @Test
    fun balancedWritesNothing() {
        val before = File(root, "sys").walk().filter { it.isFile }.associateWith { it.readText() }
        assertTrue(Engine(chip, memory).apply(Setup()))
        for ((file, text) in before) assertEquals(text, file.readText())
        assertNull(memory.text)
    }

    @Test
    fun batteryAndBack() {
        val engine = Engine(chip, memory)
        assertTrue(engine.apply(Profile.BATTERY.setup!!))
        assertEquals("1516800", cpu(0, "scaling_max_freq"))
        assertEquals("1766400", cpu(4, "scaling_max_freq"))
        assertEquals("4", gpu("max_pwrlevel"))
        assertEquals("6", gpu("min_pwrlevel"))
        assertEquals("691200", cpu(0, "scaling_min_freq"))

        // As if the process had died in between
        assertTrue(Engine(chip, memory).apply(Setup()))
        assertEquals("1900800", cpu(0, "scaling_max_freq"))
        assertEquals("2803200", cpu(4, "scaling_max_freq"))
        assertEquals("1056000", cpu(4, "scaling_min_freq"))
        assertEquals("walt", cpu(4, "scaling_governor"))
        assertEquals("0", gpu("max_pwrlevel"))
    }

    @Test
    fun performanceChangesHeat() {
        val engine = Engine(chip, memory)
        engine.apply(Profile.PERFORMANCE.setup!!)
        assertEquals("9", node("sys/class/thermal/thermal_message/sconfig"))
        assertEquals("5", gpu("min_pwrlevel"))
        engine.apply(Setup())
        assertEquals("0", node("sys/class/thermal/thermal_message/sconfig"))
        assertEquals("6", gpu("min_pwrlevel"))
    }

    @Test
    fun keepsTheGpu() {
        val engine = Engine(chip, memory)
        val setup = Profile.BATTERY.setup!!
        engine.apply(setup)
        File(root, "sys/class/kgsl/kgsl-3d0/max_pwrlevel").writeText("0")
        engine.keep(setup)
        assertEquals("4", gpu("max_pwrlevel"))
    }

    @Test
    fun limitsNeverCross() {
        val able = chip.abilities(Block.BIG)!!
        val stock = Limits(1_056_000, 2_803_200, "walt")
        // A maximum below the minimum of the ROM
        assertEquals(
            Limits(806_400, 806_400, "walt"),
            Engine.resolve(Limits(max = 806_400), stock, able),
        )
        assertEquals(
            Limits(2_803_200, 2_803_200, "walt"),
            Engine.resolve(Limits(min = 9_000_000), stock, able),
        )
        for (min in able.frequencies + null) for (max in able.frequencies + null) {
            val limits = Engine.resolve(Limits(min, max, "nothing"), stock, able)
            assertTrue(limits.min!! <= limits.max!!)
            assertEquals("walt", limits.governor)
        }
    }

    @Test
    fun missingKernelFilesAreNoCrash() {
        val empty = Chip(Nodes(folder.newFolder()))
        assertNull(empty.abilities(Block.GPU))
        assertTrue(Engine(empty, memory).apply(Profile.PERFORMANCE.setup!!))
        assertNull(Monitor(Nodes(folder.newFolder())).read().heat)
    }

    @Test
    fun monitorReads() {
        val reading = Monitor(Nodes(root)).read()
        assertEquals(1_766_400, reading.big)
        assertEquals(465_000, reading.gpu)
        assertEquals(34, reading.gpuLoad)
        assertEquals(36.4f, reading.heat!!, 0.01f)
    }

    @Test
    fun settingsSurviveTheDisk() {
        val settings = Settings(
            rules = mapOf(
                "a.game" to Rule(Profile.PERFORMANCE, 120, true),
                "a.reader" to Rule(refreshRate = 60),
            ),
            keepAfterBoot = false,
        ).customize(Block.GPU, Limits(max = 785_000, governor = "powersave"))
            .let { it.copy(custom = it.custom.copy(heat = Heat.GAME)) }
        assertEquals(Profile.CUSTOM, settings.profile)
        assertEquals(settings, Settings.fromJson(JSONObject(settings.toJson().toString())))
        assertEquals(Settings(), Settings.fromJson(JSONObject()))
        assertTrue(settings.with("a.reader", Rule()).rules.keys == setOf("a.game"))
    }
}
