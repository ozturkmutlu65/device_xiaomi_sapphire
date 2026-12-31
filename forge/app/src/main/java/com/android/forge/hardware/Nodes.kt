/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

import java.io.File
import java.io.IOException

/**
 * The files of the kernel under /sys.
 *
 * @param root Another place to look for them, in tests and on an emulator
 */
class Nodes(private val root: File = File("/")) {
    fun read(path: String): String? = try {
        File(root, path).readText().trim()
    } catch (_: IOException) {
        null
    }

    fun int(path: String): Int? = read(path)?.toIntOrNull()

    /** The numbers or names in a file, whatever separates them. */
    fun list(path: String): List<String> =
        read(path)?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }.orEmpty()

    /** @return Whether the kernel took it */
    fun write(path: String, value: Any): Boolean = try {
        File(root, path).writeText(value.toString())
        true
    } catch (_: IOException) {
        false
    }
}
