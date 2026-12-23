package it.polimi.webeep.core.datastore

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import java.security.KeyStore

/**
 * Removes what the pre-1.1.0 EncryptedSharedPreferences store left on the device.
 *
 * The old session is no longer imported (users upgrading from before 1.1.0 sign in again), but the
 * file is still deleted so an encrypted copy of a token is never kept for no reason.
 *
 * Once it has succeeded it is not repeated at every start, which would open the Keystore for nothing. The record of that
 * is a plain preferences file of its own: it holds no user data and must not depend on the stores it cleans up after.
 */
internal object LegacySecurePrefsCleanup {

    private const val TAG = "LegacyPrefsCleanup"
    private const val PREFS_NAME = "webeep_secure_prefs"
    private const val STATE_PREFS_NAME = "webeep_legacy_cleanup"
    private const val KEY_DONE = "done"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    /** Default alias of the master key that `androidx.security.crypto.MasterKey` created; not the current `webeep_master_key`. */
    private const val LEGACY_MASTER_KEY_ALIAS = "_androidx_security_master_key_"

    /** [run], unless an earlier run on this install succeeded. Blocking. */
    fun runOnce(context: Context, deleteMasterKey: () -> Unit = ::deleteLegacyMasterKey) {
        if (!state(context).getBoolean(KEY_DONE, false)) run(context, deleteMasterKey)
    }

    /**
     * Deletes the legacy preferences file and its Keystore master key. Failures are logged and ignored; the next
     * [runOnce] then tries again. Blocking.
     */
    fun run(context: Context, deleteMasterKey: () -> Unit = ::deleteLegacyMasterKey) {
        val fileDeleted = try {
            context.deleteSharedPreferences(PREFS_NAME)
        } catch (_: Exception) {
            false
        }
        if (!fileDeleted) Log.w(TAG, "Unable to delete legacy secure prefs")
        val keyDeleted = try {
            deleteMasterKey()
            true
        } catch (_: Exception) {
            Log.w(TAG, "Unable to delete legacy master key")
            false
        }
        state(context).edit().putBoolean(KEY_DONE, fileDeleted && keyDeleted).apply()
    }

    /** Removes the legacy master key, if there is one. */
    fun deleteLegacyMasterKey() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(LEGACY_MASTER_KEY_ALIAS)) keyStore.deleteEntry(LEGACY_MASTER_KEY_ALIAS)
    }

    private fun state(context: Context): SharedPreferences = context.getSharedPreferences(STATE_PREFS_NAME, Context.MODE_PRIVATE)
}
