package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectRatioOption
import com.example.data.model.StoryPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.momentraPrefs: DataStore<Preferences> by preferencesDataStore(name = "momentra_settings")

data class StudioPreferences(
    val defaultAspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val defaultStoryPreference: StoryPreference = StoryPreference.BOTH,
    val prefer1080p: Boolean = true,
    val burnCaptionsByDefault: Boolean = true,
    val showSafeZoneGuides: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val DEFAULT_STORY = stringPreferencesKey("default_story_mode")
        val PREFER_1080P = booleanPreferencesKey("prefer_1080p")
        val BURN_CAPTIONS = booleanPreferencesKey("burn_captions")
        val SAFE_ZONE = booleanPreferencesKey("show_safe_zone")
    }

    val preferences: Flow<StudioPreferences> = context.momentraPrefs.data.map { prefs ->
        StudioPreferences(
            defaultAspectRatio = AspectRatioOption.fromLabel(
                prefs[Keys.DEFAULT_RATIO] ?: AspectRatioOption.PORTRAIT_9_16.label
            ),
            defaultStoryPreference = runCatching {
                StoryPreference.valueOf(prefs[Keys.DEFAULT_STORY] ?: StoryPreference.BOTH.name)
            }.getOrDefault(StoryPreference.BOTH),
            prefer1080p = prefs[Keys.PREFER_1080P] ?: true,
            burnCaptionsByDefault = prefs[Keys.BURN_CAPTIONS] ?: true,
            showSafeZoneGuides = prefs[Keys.SAFE_ZONE] ?: true
        )
    }

    suspend fun setDefaultAspectRatio(ratio: AspectRatioOption) {
        context.momentraPrefs.edit { it[Keys.DEFAULT_RATIO] = ratio.label }
    }

    suspend fun setDefaultStoryPreference(pref: StoryPreference) {
        context.momentraPrefs.edit { it[Keys.DEFAULT_STORY] = pref.name }
    }

    suspend fun setPrefer1080p(enabled: Boolean) {
        context.momentraPrefs.edit { it[Keys.PREFER_1080P] = enabled }
    }

    suspend fun setBurnCaptionsByDefault(enabled: Boolean) {
        context.momentraPrefs.edit { it[Keys.BURN_CAPTIONS] = enabled }
    }

    suspend fun setShowSafeZoneGuides(enabled: Boolean) {
        context.momentraPrefs.edit { it[Keys.SAFE_ZONE] = enabled }
    }
}
