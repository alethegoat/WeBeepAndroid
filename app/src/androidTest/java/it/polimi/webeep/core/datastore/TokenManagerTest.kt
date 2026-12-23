package it.polimi.webeep.core.datastore

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TokenManagerTest {

    private lateinit var tokenManager: TokenManager
    private lateinit var application: Application

    @Before
    fun setup() {
        application = ApplicationProvider.getApplicationContext()
        // The Tink keyset and the Keystore master key are created lazily on first access.
        tokenManager = TokenManager(application, Dispatchers.IO)
        runBlocking { tokenManager.clearAll() }
    }

    @Test
    fun ensureLoaded_restoresAPersistedSessionInANewInstance() = runBlocking {
        tokenManager.saveAuthData("persisted", 7)

        val restored = TokenManager(application, Dispatchers.IO)
        assertEquals("Not loaded before ensureLoaded", SessionState.LOGGED_OUT, restored.sessionState.value)

        restored.ensureLoaded()

        assertEquals(SessionState.ACTIVE, restored.sessionState.value)
        assertEquals("persisted", restored.getTokenSync())
    }

    @Test
    fun getToken_worksWithoutEnsureLoaded() = runBlocking {
        tokenManager.saveAuthData("token", 1)

        val fresh = TokenManager(application, Dispatchers.IO)

        assertEquals("token", fresh.getToken())
        assertEquals(SessionState.ACTIVE, fresh.sessionState.value)
    }

    @Test
    fun pendingPassports_areStoredListedAndCleared() = runBlocking {
        tokenManager.savePendingPassport("111")
        tokenManager.savePendingPassport("222")

        assertEquals(listOf("111", "222"), tokenManager.getPendingPassports())
        assertEquals("222", tokenManager.getPendingPassports().lastOrNull())

        tokenManager.clearPendingPassport()

        assertTrue(tokenManager.getPendingPassports().isEmpty())
    }

    @Test
    fun saveAuthData_updatesStateAndCache() = runBlocking {
        // Given
        val dummyToken = "abc123securetoken"
        val userId = 999

        // When
        tokenManager.saveAuthData(
            token = dummyToken,
            userId = userId
        )

        // Then
        assertEquals("Token sincrono aggiornato", dummyToken, tokenManager.getTokenSync())
        assertEquals("Token asincrono letto da preferenze", dummyToken, tokenManager.getToken())
        assertEquals("UserId letto da preferenze", userId, tokenManager.getUserId())
        assertEquals("Session active", SessionState.ACTIVE, tokenManager.sessionState.value)
        assertEquals("wsToken emit value", dummyToken, tokenManager.wsToken.first())
    }

    @Test
    fun expireSessionSync_dropsTheTokenAtOnceAndKeepsTheUserId() = runBlocking {
        // Given
        tokenManager.saveAuthData("token", 1)

        // When
        tokenManager.expireSessionSync("token")

        // Then
        assertNull("Token sincrono deve essere null", tokenManager.getTokenSync())
        assertNull("Token asincrono deve essere null", tokenManager.getToken())
        assertEquals("Session expired", SessionState.EXPIRED, tokenManager.sessionState.value)
        assertEquals(1, tokenManager.getUserId())
        assertNull("wsToken emit null", tokenManager.wsToken.first())
    }

    @Test
    fun clearAll_clearsAllPersistedData() = runBlocking {
        // Given
        tokenManager.saveAuthData("token", 1)

        // When
        tokenManager.clearAll()

        // Then
        assertNull("Token must be null", tokenManager.getToken())
        assertNull("UserId must be null", tokenManager.getUserId())
        assertEquals("State should be logged out", SessionState.LOGGED_OUT, tokenManager.sessionState.value)
    }

    @Test
    fun destroy_removesThePersistedEntriesAndTheStoreStaysUsable() = runBlocking {
        tokenManager.saveAuthData("token", 1)
        val file = File(application.noBackupFilesDir, "webeep_secure.preferences_pb")

        SecureStore(application).destroy()

        assertFalse(file.exists())

        tokenManager.saveAuthData("again", 2)
        val restored = TokenManager(application, Dispatchers.IO)
        assertEquals("again", restored.getToken())
    }

    @Test
    fun persistedValues_areNotStoredInClear() = runBlocking {
        tokenManager.saveAuthData("plaintext-token-marker", 3)

        val raw = String(File(application.noBackupFilesDir, "webeep_secure.preferences_pb").readBytes(), Charsets.ISO_8859_1)

        assertFalse(raw.contains("plaintext-token-marker"))
    }

    @Test
    fun legacyPrefsFile_isDeletedOnLoadAndNeverImported() = runBlocking {
        // setup() has already cleaned up once: start again like an install that never did.
        application.getSharedPreferences("webeep_legacy_cleanup", Context.MODE_PRIVATE).edit().clear().commit()
        legacyPrefsFile().apply {
            parentFile?.mkdirs()
            writeText("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"x\">garbage</string></map>")
        }

        val manager = TokenManager(application, Dispatchers.IO)
        manager.ensureLoaded()

        assertNull(manager.getTokenSync())
        assertEquals(SessionState.LOGGED_OUT, manager.sessionState.value)
        assertFalse("Legacy file deleted", legacyPrefsFile().exists())
    }

    private fun legacyPrefsFile() = File(application.dataDir, "shared_prefs/$LEGACY_PREFS_NAME.xml")

    private companion object {
        const val LEGACY_PREFS_NAME = "webeep_secure_prefs"
    }
}
