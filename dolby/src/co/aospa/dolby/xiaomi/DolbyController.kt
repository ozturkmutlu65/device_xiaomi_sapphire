/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.xiaomi

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioManager.AudioPlaybackCallback
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.util.Log
import androidx.preference.PreferenceManager
import co.aospa.dolby.xiaomi.DolbyConstants.Companion.dlog
import co.aospa.dolby.xiaomi.DolbyConstants.DsParam

internal class DolbyController private constructor(
    private val context: Context
) {
    private var dolbyEffect: DolbyAudioEffect? = createEffect()
    private val audioManager = context.getSystemService(AudioManager::class.java)!!
    private val handler = Handler(context.mainLooper)

    // Restore current profile on every media session
    private val playbackCallback = object : AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            val isPlaying = configs.any {
                it.playerState == AudioPlaybackConfiguration.PLAYER_STATE_STARTED
            }
            dlog(TAG, "onPlaybackConfigChanged: isPlaying=$isPlaying")
            if (isPlaying)
                setCurrentProfile()
        }
    }

    // Restore current profile on audio device change
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
            dlog(TAG, "onAudioDevicesAdded")
            setCurrentProfile()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
            dlog(TAG, "onAudioDevicesRemoved")
            setCurrentProfile()
        }
    }

    private var registerCallbacks = false
        set(value) {
            if (field == value) return
            field = value
            dlog(TAG, "setRegisterCallbacks($value)")
            if (value) {
                audioManager.registerAudioPlaybackCallback(playbackCallback, handler)
                audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
            } else {
                audioManager.unregisterAudioPlaybackCallback(playbackCallback)
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            }
        }

    val available: Boolean
        get() = dolbyEffect != null

    var dsOn: Boolean
        get() = read(false) { it.dsOn }
        set(value) {
            dlog(TAG, "setDsOn: $value")
            write { it.dsOn = value }
            registerCallbacks = value && available
            if (value)
                setCurrentProfile()
        }

    var profile: Int
        get() = read(-1) { it.profile }
        set(value) {
            dlog(TAG, "setProfile: $value")
            write { it.profile = value }
        }

    fun onBootCompleted() {
        dlog(TAG, "onBootCompleted")

        // Restore our main settings
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        dsOn = prefs.getBoolean(DolbyConstants.PREF_ENABLE, true)
        if (!available) return

        context.resources.getStringArray(R.array.dolby_profile_values)
                .map { it.toInt() }
                .forEach { profile ->
                    // Reset dolby first to prevent it from loading bad settings
                    write { it.resetProfileSpecificSettings(profile) }
                    // Now restore our profile-specific settings
                    restoreSettings(profile)
                }

        // Finally restore the current profile.
        setCurrentProfile()
    }

    /** Only touches what the user has changed, the rest stays as in dax-default.xml */
    private fun restoreSettings(profile: Int) {
        dlog(TAG, "restoreSettings(profile=$profile)")
        val prefs = context.getSharedPreferences("profile_$profile", Context.MODE_PRIVATE)
        prefs.getString(DolbyConstants.PREF_PRESET, null)?.let { setPreset(it, profile) }
        prefs.getString(DolbyConstants.PREF_IEQ, null)?.let { setIeqPreset(it.toInt(), profile) }
        prefs.getString(DolbyConstants.PREF_STEREO, null)
                ?.let { setStereoWideningAmount(it.toInt(), profile) }
        prefs.getString(DolbyConstants.PREF_DIALOGUE, null)
                ?.let { setDialogueEnhancerAmount(it.toInt(), profile) }
        if (prefs.contains(DolbyConstants.PREF_HP_VIRTUALIZER))
            setHeadphoneVirtEnabled(
                prefs.getBoolean(DolbyConstants.PREF_HP_VIRTUALIZER, false), profile)
        if (prefs.contains(DolbyConstants.PREF_SPK_VIRTUALIZER))
            setSpeakerVirtEnabled(
                prefs.getBoolean(DolbyConstants.PREF_SPK_VIRTUALIZER, false), profile)
        if (prefs.contains(DolbyConstants.PREF_BASS))
            setBassEnhancerEnabled(prefs.getBoolean(DolbyConstants.PREF_BASS, false), profile)
        if (prefs.contains(DolbyConstants.PREF_VOLUME))
            setVolumeLevelerEnabled(prefs.getBoolean(DolbyConstants.PREF_VOLUME, false), profile)
    }

    private fun createEffect(): DolbyAudioEffect? =
        try {
            DolbyAudioEffect(EFFECT_PRIORITY, audioSession = 0)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Dolby effect is not available", e)
            null
        }

    /** Reads from the effect, [default] when it isn't available or doesn't answer */
    private fun <T> read(default: T, block: (DolbyAudioEffect) -> T): T =
        try {
            dolbyEffect?.let(block) ?: default
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to read from the effect", e)
            default
        }

    private fun write(block: (DolbyAudioEffect) -> Unit) {
        try {
            if (dolbyEffect?.hasControl() != true) {
                Log.w(TAG, "No control over the effect, recreating it")
                dolbyEffect?.release()
                dolbyEffect = createEffect()
            }
            dolbyEffect?.let(block)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to write to the effect", e)
        }
    }

    private fun setCurrentProfile() {
        dlog(TAG, "setCurrentProfile")
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        profile = (prefs.getString(DolbyConstants.PREF_PROFILE, null) ?: "0" /*dynamic*/).toInt()
    }

    fun getProfileName(): String? {
        val index = context.resources.getStringArray(R.array.dolby_profile_values)
                .indexOf(profile.toString())
        return if (index == -1) null else context.resources.getStringArray(
            R.array.dolby_profile_entries
        )[index]
    }

    fun resetProfileSpecificSettings() {
        dlog(TAG, "resetProfileSpecificSettings")
        val current = profile
        write { it.resetProfileSpecificSettings(current) }
        context.deleteSharedPreferences("profile_$current")
    }

    fun getPreset(profile: Int = this.profile): String =
        read("") {
            it.getDapParameter(DsParam.GEQ_BAND_GAINS, profile).joinToString(separator = ",")
        }

    fun setPreset(value: String, profile: Int = this.profile) {
        dlog(TAG, "setPreset: $value")
        val gains = value.split(",").map { it.toInt() }.toIntArray()
        write { it.setDapParameter(DsParam.GEQ_BAND_GAINS, gains, profile) }
    }

    fun getHeadphoneVirtEnabled(profile: Int = this.profile): Boolean =
        read(false) { it.getDapParameterBool(DsParam.HEADPHONE_VIRTUALIZER, profile) }

    fun setHeadphoneVirtEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setHeadphoneVirtEnabled: $value")
        write { it.setDapParameter(DsParam.HEADPHONE_VIRTUALIZER, value, profile) }
    }

    fun getSpeakerVirtEnabled(profile: Int = this.profile): Boolean =
        read(false) { it.getDapParameterBool(DsParam.SPEAKER_VIRTUALIZER, profile) }

    fun setSpeakerVirtEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setSpeakerVirtEnabled: $value")
        write { it.setDapParameter(DsParam.SPEAKER_VIRTUALIZER, value, profile) }
    }

    fun getBassEnhancerEnabled(profile: Int = this.profile): Boolean =
        read(false) { it.getDapParameterBool(DsParam.BASS_ENHANCER_ENABLE, profile) }

    fun setBassEnhancerEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setBassEnhancerEnabled: $value")
        write { it.setDapParameter(DsParam.BASS_ENHANCER_ENABLE, value, profile) }
    }

    fun getVolumeLevelerEnabled(profile: Int = this.profile): Boolean =
        read(false) { it.getDapParameterBool(DsParam.VOLUME_LEVELER_ENABLE, profile) }

    fun setVolumeLevelerEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setVolumeLevelerEnabled: $value")
        write { it.setDapParameter(DsParam.VOLUME_LEVELER_ENABLE, value, profile) }
    }

    fun getStereoWideningAmount(profile: Int = this.profile): Int =
        read(0) { it.getDapParameterInt(DsParam.STEREO_WIDENING_AMOUNT, profile) }

    fun setStereoWideningAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setStereoWideningAmount: $value")
        write { it.setDapParameter(DsParam.STEREO_WIDENING_AMOUNT, value, profile) }
    }

    fun getIeqPreset(profile: Int = this.profile): Int =
        read(0) { it.getDapParameterInt(DsParam.IEQ_PRESET, profile) }

    fun setIeqPreset(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setIeqPreset: $value")
        write { it.setDapParameter(DsParam.IEQ_PRESET, value, profile) }
    }

    fun getDialogueEnhancerAmount(profile: Int = this.profile): Int =
        read(0) {
            if (it.getDapParameterBool(DsParam.DIALOGUE_ENHANCER_ENABLE, profile))
                it.getDapParameterInt(DsParam.DIALOGUE_ENHANCER_AMOUNT, profile)
            else 0
        }

    fun setDialogueEnhancerAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setDialogueEnhancerAmount: $value")
        write {
            it.setDapParameter(DsParam.DIALOGUE_ENHANCER_ENABLE, (value > 0), profile)
            it.setDapParameter(DsParam.DIALOGUE_ENHANCER_AMOUNT, value, profile)
        }
    }

    companion object {
        private const val TAG = "DolbyController"
        private const val EFFECT_PRIORITY = 100

        @Volatile
        private var instance: DolbyController? = null

        fun getInstance(context: Context) =
            instance ?: synchronized(this) {
                instance ?: DolbyController(context).also { instance = it }
            }
    }
}
