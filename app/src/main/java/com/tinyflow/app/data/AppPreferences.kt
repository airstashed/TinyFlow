package com.tinyflow.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tinyflow.app.asr.SmartCleanupOptions
import com.tinyflow.app.models.ModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tinyflow_prefs")

data class UserSettings(
    val activePack: String = ModelCatalog.DEFAULT_PACK,
    val activeLang: String = ModelCatalog.DEFAULT_LANG,
    val beamWidth: Int = 4,
    val smartCleanupEnabled: Boolean = true,
    val removeFillers: Boolean = true,
    val spokenPunctuation: Boolean = true,
    val selfCorrection: Boolean = true,
    val autoCapitalize: Boolean = true,
    val overlayEnabled: Boolean = false,
    val showBubbleOnlyInTextField: Boolean = true,
    val hapticFeedback: Boolean = true,
    val autoPasteFallback: Boolean = true,
    val autoSaveNotes: Boolean = true,
    val threads: Int = 0 // 0 = auto big-core pin
) {
    fun toCleanupOptions(): SmartCleanupOptions = SmartCleanupOptions(
        enabled = smartCleanupEnabled,
        removeFillers = removeFillers,
        spokenPunctuation = spokenPunctuation,
        selfCorrection = selfCorrection,
        autoCapitalize = autoCapitalize
    )
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val ACTIVE_PACK = stringPreferencesKey("active_pack")
        val ACTIVE_LANG = stringPreferencesKey("active_lang")
        val BEAM_WIDTH = intPreferencesKey("beam_width")
        val SMART_CLEANUP = booleanPreferencesKey("smart_cleanup")
        val REMOVE_FILLERS = booleanPreferencesKey("remove_fillers")
        val SPOKEN_PUNCT = booleanPreferencesKey("spoken_punct")
        val SELF_CORRECTION = booleanPreferencesKey("self_correction")
        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val BUBBLE_ONLY_TEXT = booleanPreferencesKey("bubble_only_text")
        val HAPTIC = booleanPreferencesKey("haptic")
        val AUTO_PASTE = booleanPreferencesKey("auto_paste")
        val AUTO_SAVE_NOTES = booleanPreferencesKey("auto_save_notes")
        val THREADS = intPreferencesKey("threads")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            activePack = prefs[Keys.ACTIVE_PACK] ?: ModelCatalog.DEFAULT_PACK,
            activeLang = prefs[Keys.ACTIVE_LANG] ?: ModelCatalog.DEFAULT_LANG,
            beamWidth = prefs[Keys.BEAM_WIDTH] ?: 4,
            smartCleanupEnabled = prefs[Keys.SMART_CLEANUP] ?: true,
            removeFillers = prefs[Keys.REMOVE_FILLERS] ?: true,
            spokenPunctuation = prefs[Keys.SPOKEN_PUNCT] ?: true,
            selfCorrection = prefs[Keys.SELF_CORRECTION] ?: true,
            autoCapitalize = prefs[Keys.AUTO_CAP] ?: true,
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            showBubbleOnlyInTextField = prefs[Keys.BUBBLE_ONLY_TEXT] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
            autoPasteFallback = prefs[Keys.AUTO_PASTE] ?: true,
            autoSaveNotes = prefs[Keys.AUTO_SAVE_NOTES] ?: true,
            threads = prefs[Keys.THREADS] ?: 0
        )
    }

    suspend fun setActiveLanguage(packFile: String, langCode: String) {
        context.dataStore.edit {
            it[Keys.ACTIVE_PACK] = packFile
            it[Keys.ACTIVE_LANG] = langCode
        }
    }

    suspend fun setBeamWidth(beam: Int) {
        context.dataStore.edit { it[Keys.BEAM_WIDTH] = beam.coerceIn(1, 8) }
    }

    suspend fun setSmartCleanup(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SMART_CLEANUP] = enabled }
    }

    suspend fun setRemoveFillers(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMOVE_FILLERS] = enabled }
    }

    suspend fun setSpokenPunctuation(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SPOKEN_PUNCT] = enabled }
    }

    suspend fun setSelfCorrection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SELF_CORRECTION] = enabled }
    }

    suspend fun setAutoCapitalize(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CAP] = enabled }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setShowBubbleOnlyInTextField(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUBBLE_ONLY_TEXT] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC] = enabled }
    }

    suspend fun setAutoPasteFallback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PASTE] = enabled }
    }

    suspend fun setAutoSaveNotes(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SAVE_NOTES] = enabled }
    }

    suspend fun setThreads(threads: Int) {
        context.dataStore.edit { it[Keys.THREADS] = threads.coerceIn(0, 8) }
    }
}
