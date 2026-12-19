package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.TtsProviderMode
import com.example.model.UiLanguage
import com.example.model.enumOrDefault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "audioverse_prefs")

class PreferencesRepository(private val context: Context) {
    private val keyUiLang = stringPreferencesKey("ui_lang")
    private val keyTtsMode = stringPreferencesKey("tts_mode")

    val uiLanguage: Flow<UiLanguage> = context.studioDataStore.data.map { prefs ->
        enumOrDefault(prefs[keyUiLang], UiLanguage.EN)
    }

    val ttsProviderMode: Flow<TtsProviderMode> = context.studioDataStore.data.map { prefs ->
        enumOrDefault(prefs[keyTtsMode], TtsProviderMode.GEMINI_CLOUD)
    }

    suspend fun setUiLanguage(lang: UiLanguage) {
        context.studioDataStore.edit { it[keyUiLang] = lang.name }
    }

    suspend fun setTtsProviderMode(mode: TtsProviderMode) {
        context.studioDataStore.edit { it[keyTtsMode] = mode.name }
    }
}
