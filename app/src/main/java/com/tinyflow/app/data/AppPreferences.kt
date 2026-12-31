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
import com.tinyflow.app.asr.VoiceSnippet
import com.tinyflow.app.models.ModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tinyflow_prefs")

data class UserSettings(
    val activePack: String = ModelCatalog.DEFAULT_PACK,
    val activeLang: String = ModelCatalog.DEFAULT_LANG,
    val beamWidth: Int = 4,
    val smartCleanupEnabled: Boolean = true,
    val removeFillers: Boolean = true,
    val spokenPunctuation: Boolean = true,
    val selfCorrection: Boolean = true,
    val formatLists: Boolean = true,
    val autoCapitalize: Boolean = true,
    val customVocabulary: String = "",
    val snippets: List<VoiceSnippet> = emptyList(),
    val overlayEnabled: Boolean = false,
    val autoShowOverlayOnlyInTextFields: Boolean = true,
    val autoDetectLanguage: Boolean = false,
    val autoReturnKeyboard: Boolean = false,
    val hapticFeedback: Boolean = true,
    val autoSaveNotes: Boolean = true,
    val threads: Int = 0 // 0 = auto big-core pin
) {
    fun toCleanupOptions(): SmartCleanupOptions = SmartCleanupOptions(
        enabled = smartCleanupEnabled,
        removeFillers = removeFillers,
        spokenPunctuation = spokenPunctuation,
        selfCorrection = selfCorrection,
        formatLists = formatLists,
        autoCapitalize = autoCapitalize,
        snippets = snippets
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
        val FORMAT_LISTS = booleanPreferencesKey("format_lists")
        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val CUSTOM_VOCAB = stringPreferencesKey("custom_vocab")
        val SNIPPETS_JSON = stringPreferencesKey("snippets_json")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val AUTO_SHOW_TEXT_FIELDS = booleanPreferencesKey("auto_show_text_fields")
        val AUTO_DETECT_LANG = booleanPreferencesKey("auto_detect_lang")
        val AUTO_RETURN_KEYBOARD = booleanPreferencesKey("auto_return_keyboard")
        val HAPTIC = booleanPreferencesKey("haptic")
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
            formatLists = prefs[Keys.FORMAT_LISTS] ?: true,
            autoCapitalize = prefs[Keys.AUTO_CAP] ?: true,
            customVocabulary = prefs[Keys.CUSTOM_VOCAB] ?: "",
            snippets = parseSnippets(prefs[Keys.SNIPPETS_JSON]),
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            autoShowOverlayOnlyInTextFields = prefs[Keys.AUTO_SHOW_TEXT_FIELDS] ?: true,
            autoDetectLanguage = prefs[Keys.AUTO_DETECT_LANG] ?: false,
            autoReturnKeyboard = prefs[Keys.AUTO_RETURN_KEYBOARD] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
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

    suspend fun setFormatLists(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FORMAT_LISTS] = enabled }
    }

    suspend fun setAutoCapitalize(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CAP] = enabled }
    }

    suspend fun setCustomVocabulary(vocab: String) {
        context.dataStore.edit { it[Keys.CUSTOM_VOCAB] = vocab.trim() }
    }

    suspend fun setSnippets(snippets: List<VoiceSnippet>) {
        context.dataStore.edit { it[Keys.SNIPPETS_JSON] = encodeSnippets(snippets) }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setAutoShowOverlayOnlyInTextFields(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SHOW_TEXT_FIELDS] = enabled }
    }

    suspend fun setAutoDetectLanguage(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DETECT_LANG] = enabled }
    }

    suspend fun setAutoReturnKeyboard(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RETURN_KEYBOARD] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC] = enabled }
    }

    suspend fun setAutoSaveNotes(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SAVE_NOTES] = enabled }
    }

    suspend fun setThreads(threads: Int) {
        context.dataStore.edit { it[Keys.THREADS] = threads.coerceIn(0, 8) }
    }

    private fun parseSnippets(json: String?): List<VoiceSnippet> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val trigger = obj.optString("trigger", "").trim()
                    val expansion = obj.optString("expansion", "")
                    if (trigger.isNotEmpty() && expansion.isNotEmpty()) {
                        add(VoiceSnippet(trigger, expansion))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeSnippets(list: List<VoiceSnippet>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("trigger", s.trigger.trim())
                    put("expansion", s.expansion)
                }
            )
        }
        return arr.toString()
    }
}
