/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.data

import com.android.forge.core.Profile
import com.android.forge.core.Rule
import com.android.forge.core.Setup
import com.android.forge.hardware.Block
import com.android.forge.hardware.Heat
import com.android.forge.hardware.Limits
import com.android.forge.hardware.TouchTuning
import org.json.JSONObject

/**
 * Everything the user can choose.
 *
 * @param custom The setup of [Profile.CUSTOM]
 * @param rules By package
 * @param keepAfterBoot Whether the profile stays after a restart, or goes back to balanced
 */
data class Settings(
    val profile: Profile = Profile.BALANCED,
    val custom: Setup = Setup(),
    val rules: Map<String, Rule> = mapOf(),
    val touch: TouchTuning = TouchTuning(),
    val keepAfterBoot: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val pureBlack: Boolean = false,
) {
    enum class ThemeMode { SYSTEM, LIGHT, DARK }

    fun setup(profile: Profile): Setup = profile.setup ?: custom

    fun with(app: String, rule: Rule) =
        copy(rules = if (rule.isEmpty) rules - app else rules + (app to rule))

    /** Changes a part of the custom profile and uses it. */
    fun customize(block: Block, limits: Limits) =
        copy(profile = Profile.CUSTOM, custom = custom.with(block, limits))

    fun toJson(): JSONObject = JSONObject()
        .put("profile", profile.name)
        .put("heat", custom.heat.name)
        .put(
            "custom",
            JSONObject().also { json ->
                for ((block, limits) in custom.limits) {
                    json.put(
                        block.name,
                        JSONObject()
                            .putOpt("min", limits.min)
                            .putOpt("max", limits.max)
                            .putOpt("governor", limits.governor),
                    )
                }
            },
        )
        .put(
            "rules",
            JSONObject().also { json ->
                for ((app, rule) in rules) {
                    json.put(
                        app,
                        JSONObject()
                            .putOpt("profile", rule.profile?.name)
                            .putOpt("refreshRate", rule.refreshRate)
                            .put("gameTouch", rule.gameTouch),
                    )
                }
            },
        )
        .put("sensitivity", touch.sensitivity)
        .put("following", touch.following)
        .put("edges", touch.edges)
        .put("keepAfterBoot", keepAfterBoot)
        .put("themeMode", themeMode.name)
        .put("dynamicColor", dynamicColor)
        .put("pureBlack", pureBlack)

    companion object {
        fun fromJson(json: JSONObject): Settings {
            val defaults = Settings()
            val custom = json.optJSONObject("custom") ?: JSONObject()
            val rules = json.optJSONObject("rules") ?: JSONObject()
            return Settings(
                profile = profile(json.optString("profile")) ?: defaults.profile,
                custom = Setup(
                    limits = Block.entries.mapNotNull { block ->
                        custom.optJSONObject(block.name)?.let {
                            block to Limits(
                                min = it.number("min"),
                                max = it.number("max"),
                                governor = it.optString("governor").ifEmpty { null },
                            )
                        }
                    }.toMap(),
                    heat = Heat.entries.find { it.name == json.optString("heat") } ?: Heat.NORMAL,
                ),
                rules = rules.keys().asSequence().toList().associateWith { app ->
                    val rule = rules.getJSONObject(app)
                    Rule(
                        profile = profile(rule.optString("profile")),
                        refreshRate = rule.number("refreshRate"),
                        gameTouch = rule.optBoolean("gameTouch"),
                    )
                }.filterValues { !it.isEmpty },
                touch = TouchTuning(
                    sensitivity = json.optInt("sensitivity", defaults.touch.sensitivity)
                        .coerceIn(TouchTuning.SENSITIVITY),
                    following = json.optInt("following", defaults.touch.following)
                        .coerceIn(TouchTuning.FOLLOWING),
                    edges = json.optInt("edges", defaults.touch.edges)
                        .coerceIn(TouchTuning.EDGES),
                ),
                keepAfterBoot = json.optBoolean("keepAfterBoot", defaults.keepAfterBoot),
                themeMode = ThemeMode.entries.find { it.name == json.optString("themeMode") }
                    ?: defaults.themeMode,
                dynamicColor = json.optBoolean("dynamicColor", defaults.dynamicColor),
                pureBlack = json.optBoolean("pureBlack", defaults.pureBlack),
            )
        }

        private fun profile(name: String) = Profile.entries.find { it.name == name }

        private fun JSONObject.number(name: String) = if (has(name)) optInt(name) else null
    }
}
