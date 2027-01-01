package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.academicPortalPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "academic_portal_preferences"
)

enum class ThemePreference(val raw: String, val arabicLabel: String) {
    SYSTEM("SYSTEM", "النظام"),
    LIGHT("LIGHT", "فاتح"),
    DARK("DARK", "داكن");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.raw.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

data class UserPreferencesState(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val bookmarkedAnnouncementIds: Set<String> = emptySet(),
    val bookmarkedRegulationIds: Set<String> = emptySet()
) {
    val totalBookmarksCount: Int
        get() = bookmarkedAnnouncementIds.size + bookmarkedRegulationIds.size
}

class UserPreferencesStore(
    private val dataStore: DataStore<Preferences>
) {
    fun observePreferences(userId: String = ""): Flow<UserPreferencesState> {
        val annKey = announcementBookmarksKey(userId)
        val regKey = regulationBookmarksKey(userId)
        return dataStore.data
            .catch { err ->
                if (err is IOException) emit(emptyPreferences()) else throw err
            }
            .map { prefs ->
                UserPreferencesState(
                    themePreference = ThemePreference.fromRaw(prefs[THEME_MODE_KEY]),
                    bookmarkedAnnouncementIds = prefs[annKey].orEmpty(),
                    bookmarkedRegulationIds = prefs[regKey].orEmpty()
                )
            }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = preference.raw
        }
    }

    suspend fun toggleAnnouncementBookmark(userId: String, postId: String): Boolean {
        val cleanId = postId.trim()
        if (cleanId.isEmpty()) return false
        val key = announcementBookmarksKey(userId)
        var isNowSaved = false
        dataStore.edit { prefs ->
            val current = prefs[key].orEmpty().toMutableSet()
            if (current.contains(cleanId)) {
                current.remove(cleanId)
                isNowSaved = false
            } else {
                current.add(cleanId)
                isNowSaved = true
            }
            prefs[key] = current
        }
        return isNowSaved
    }

    suspend fun toggleRegulationBookmark(userId: String, regulationId: String): Boolean {
        val cleanId = regulationId.trim()
        if (cleanId.isEmpty()) return false
        val key = regulationBookmarksKey(userId)
        var isNowSaved = false
        dataStore.edit { prefs ->
            val current = prefs[key].orEmpty().toMutableSet()
            if (current.contains(cleanId)) {
                current.remove(cleanId)
                isNowSaved = false
            } else {
                current.add(cleanId)
                isNowSaved = true
            }
            prefs[key] = current
        }
        return isNowSaved
    }

    companion object {
        private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")

        private fun announcementBookmarksKey(userId: String): Preferences.Key<Set<String>> {
            val suffix = userId.trim().ifEmpty { "guest" }
            return stringSetPreferencesKey("bookmarked_announcements_$suffix")
        }

        private fun regulationBookmarksKey(userId: String): Preferences.Key<Set<String>> {
            val suffix = userId.trim().ifEmpty { "guest" }
            return stringSetPreferencesKey("bookmarked_regulations_$suffix")
        }

        fun create(context: Context): UserPreferencesStore {
            return UserPreferencesStore(context.applicationContext.academicPortalPreferencesDataStore)
        }
    }
}
