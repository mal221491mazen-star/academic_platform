package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.core.preferences.ThemePreference
import com.example.core.preferences.UserPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UserPreferencesStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: kotlinx.coroutines.CoroutineScope, fileName: String): UserPreferencesStore {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "$fileName.preferences_pb") }
        )
        return UserPreferencesStore(dataStore)
    }

    @Test
    fun defaultPreferences_returnsSystemThemeAndEmptyBookmarks() = runTest {
        val store = createStore(backgroundScope, "defaults")
        val state = store.observePreferences("stu_1").first()

        assertEquals(ThemePreference.SYSTEM, state.themePreference)
        assertTrue(state.bookmarkedAnnouncementIds.isEmpty())
        assertTrue(state.bookmarkedRegulationIds.isEmpty())
        assertEquals(0, state.totalBookmarksCount)
    }

    @Test
    fun setThemePreference_persistsDarkLightAndSystem() = runTest {
        val store = createStore(backgroundScope, "theme")

        store.setThemePreference(ThemePreference.DARK)
        assertEquals(ThemePreference.DARK, store.observePreferences("stu_1").first().themePreference)

        store.setThemePreference(ThemePreference.LIGHT)
        assertEquals(ThemePreference.LIGHT, store.observePreferences("stu_1").first().themePreference)

        store.setThemePreference(ThemePreference.SYSTEM)
        assertEquals(ThemePreference.SYSTEM, store.observePreferences("stu_1").first().themePreference)
    }

    @Test
    fun toggleBookmarks_addsAndRemovesAnnouncementsAndRegulations() = runTest {
        val store = createStore(backgroundScope, "bookmarks")

        val addedPost = store.toggleAnnouncementBookmark("stu_1", "post_42")
        val addedReg = store.toggleRegulationBookmark("stu_1", "reg_7")
        assertTrue(addedPost)
        assertTrue(addedReg)

        val afterAdd = store.observePreferences("stu_1").first()
        assertEquals(setOf("post_42"), afterAdd.bookmarkedAnnouncementIds)
        assertEquals(setOf("reg_7"), afterAdd.bookmarkedRegulationIds)
        assertEquals(2, afterAdd.totalBookmarksCount)

        val removedPost = store.toggleAnnouncementBookmark("stu_1", "post_42")
        assertFalse(removedPost)

        val afterRemove = store.observePreferences("stu_1").first()
        assertTrue(afterRemove.bookmarkedAnnouncementIds.isEmpty())
        assertEquals(setOf("reg_7"), afterRemove.bookmarkedRegulationIds)
        assertEquals(1, afterRemove.totalBookmarksCount)
    }

    @Test
    fun bookmarks_areIsolatedPerUserAndBlankIdsAreIgnored() = runTest {
        val store = createStore(backgroundScope, "isolation")

        assertFalse(store.toggleAnnouncementBookmark("stu_1", "   "))
        assertFalse(store.toggleRegulationBookmark("stu_1", ""))

        store.toggleAnnouncementBookmark("stu_1", "post_a")
        store.toggleRegulationBookmark("stu_2", "reg_b")

        val user1 = store.observePreferences("stu_1").first()
        val user2 = store.observePreferences("stu_2").first()

        assertEquals(setOf("post_a"), user1.bookmarkedAnnouncementIds)
        assertTrue(user1.bookmarkedRegulationIds.isEmpty())

        assertTrue(user2.bookmarkedAnnouncementIds.isEmpty())
        assertEquals(setOf("reg_b"), user2.bookmarkedRegulationIds)
    }
}
