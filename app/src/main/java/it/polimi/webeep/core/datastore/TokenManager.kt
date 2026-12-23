package it.polimi.webeep.core.datastore

import android.app.Application
import android.util.Log
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.di.IoDispatcher
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Authentication token manager for Moodle APIs.
 * Credentials are persisted through [SecureStore] (Tink AEAD + Android Keystore, DataStore file
 * excluded from backups) and mirrored in memory. The store is opened lazily: call [ensureLoaded]
 * off the main thread before reading [sessionState] or [getTokenSync].
 */
@Singleton
class TokenManager internal constructor(
    private val application: Application,
    private val storeProvider: () -> CredentialStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val deleteLegacyMasterKey: () -> Unit = LegacySecurePrefsCleanup::deleteLegacyMasterKey
) : TokenProvider {

    @Inject
    constructor(application: Application, @IoDispatcher ioDispatcher: CoroutineDispatcher) :
        this(application, { SecureStore(application) }, ioDispatcher)

    /** Logging tag. */
    companion object {
        private const val TAG = "TokenManager"
    }

    private val store: CredentialStore by lazy(storeProvider)

    private val loaded = AtomicBoolean(false)

    private val _sessionState = MutableStateFlow(SessionState.LOGGED_OUT)
    private val _wsToken = MutableStateFlow<String?>(null)

    override val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()
    override val wsToken: Flow<String?> = _wsToken.asStateFlow()

    @Volatile
    private var cachedWsToken: String? = null

    private val clearLock = Any()

    // In-memory copy of the persisted data, guarded by [clearLock]. Valid once [loaded] is true.
    private var record = AuthRecord.EMPTY

    override val isLoaded: Boolean get() = loaded.get()

    override suspend fun ensureLoaded() {
        if (loaded.get()) return
        withContext(ioDispatcher) { loadIfNeeded() }
    }

    private fun loadIfNeeded() {
        if (loaded.get()) return
        synchronized(clearLock) {
            if (loaded.get()) return
            record = readPersistedRecord()
            publish()
            loaded.set(true)
        }
    }

    private fun readPersistedRecord(): AuthRecord {
        LegacySecurePrefsCleanup.runOnce(application, deleteLegacyMasterKey)
        return AuthRecord.fromMap(store.readAll())
    }

    override fun getTokenSync(): String? = cachedWsToken

    override suspend fun saveAuthData(token: String, userId: Int) {
        withContext(ioDispatcher) {
            synchronized(clearLock) {
                val updated = AuthRecord(token = token, userId = userId)
                if (!persist(updated)) {
                    throw SecurityException("Impossibile persistere i dati di autenticazione in modo sicuro")
                }
                record = updated
                publish()
                loaded.set(true)
            }
        }
    }

    override suspend fun updateUserId(token: String, userId: Int) {
        withContext(ioDispatcher) {
            synchronized(clearLock) {
                loadIfNeeded()
                if (record.token != token) return@synchronized
                val updated = record.copy(userId = userId)
                if (!persist(updated)) {
                    throw SecurityException("Impossibile aggiornare l'utente")
                }
                record = updated
                publish()
            }
        }
    }

    override suspend fun getToken(): String? = withContext(ioDispatcher) {
        loadIfNeeded()
        synchronized(clearLock) {
            record.token.also { cachedWsToken = it }
        }
    }

    override suspend fun getUserId(): Int? = withContext(ioDispatcher) {
        loadIfNeeded()
        synchronized(clearLock) { record.userId }
    }

    override suspend fun clearAll() {
        withContext(ioDispatcher) {
            clearInternal()
        }
    }

    override fun expireSessionSync(rejectedToken: String) {
        // Compare and clear under one lock, so a login cannot slip in between.
        synchronized(clearLock) {
            loadIfNeeded()
            if (record.token != rejectedToken) return
            record = record.copy(token = null)
            // A failed write is tolerated: the next start has the same token rejected again and nothing is lost.
            persist(record)
            publish()
        }
    }

    // The passport calls encrypt and write to disk: they run on IO because the login screen calls them from the main thread.
    override suspend fun savePendingPassport(passport: String) {
        withContext(ioDispatcher) {
            synchronized(clearLock) {
                loadIfNeeded()
                val now = System.currentTimeMillis()
                val entries = PendingPassports.add(PendingPassports.parse(record.passports, now), passport, now)
                record = record.copy(passports = PendingPassports.serialize(entries))
                persist(record)
            }
        }
    }

    override suspend fun getPendingPassports(): List<String> = withContext(ioDispatcher) {
        synchronized(clearLock) { readPassportList() }
    }

    override suspend fun clearPendingPassport() {
        withContext(ioDispatcher) {
            synchronized(clearLock) {
                loadIfNeeded()
                record = record.copy(passports = null)
                persist(record)
            }
        }
    }

    private fun readPassportList(): List<String> {
        loadIfNeeded()
        return PendingPassports.parse(record.passports, System.currentTimeMillis()).map { it.passport }
    }

    private fun clearInternal() {
        synchronized(clearLock) {
            record = AuthRecord.EMPTY
            if (!persist(record)) destroyStore()
            LegacySecurePrefsCleanup.run(application, deleteLegacyMasterKey)
            publish()
            loaded.set(true)
        }
    }

    /** Writes [updated] to the secure store; never falls back to cleartext. */
    private fun persist(updated: AuthRecord): Boolean = runCatchingCancellable { store.replaceAll(updated.toMap()) }
        .onFailure { Log.w(TAG, "Unable to persist secure session data") }
        .isSuccess

    private fun destroyStore() {
        runCatchingCancellable { store.destroy() }.onFailure { Log.w(TAG, "Unable to destroy the secure store") }
    }

    private fun publish() {
        val token = record.token
        cachedWsToken = token
        _wsToken.value = token
        _sessionState.value = when {
            token != null -> SessionState.ACTIVE
            record.userId != null -> SessionState.EXPIRED
            else -> SessionState.LOGGED_OUT
        }
    }
}

/** Persisted session fields; stored as individual encrypted string values. */
internal data class AuthRecord(val token: String? = null, val userId: Int? = null, val passports: String? = null) {
    fun isEmpty(): Boolean = toMap().isEmpty()

    /** Flat form that is stored; absent and empty fields are omitted. The keys are the persisted format and must not change. */
    fun toMap(): Map<String, String> = buildMap {
        token?.let { put(KEY_WS_TOKEN, it) }
        userId?.let { put(KEY_USER_ID, it.toString()) }
        passports?.takeIf { it.isNotEmpty() }?.let { put(KEY_PENDING_PASSPORTS, it) }
    }

    // Never leak credentials through logs or crash reports.
    override fun toString(): String = "AuthRecord(token=${if (token != null) "***" else null}, userId=$userId, " +
        "passports=${if (passports != null) "***" else null})"

    /** Persisted keys of the session record. They are the stored format and must not change. */
    companion object {
        const val KEY_WS_TOKEN = "ws_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_PENDING_PASSPORTS = "pending_sso_passports"
        private const val USER_ID_DEFAULT = -1

        val EMPTY = AuthRecord()

        /** Inverse of [toMap]; the legacy `-1` user id sentinel reads as unknown. */
        fun fromMap(values: Map<String, String>): AuthRecord = AuthRecord(
            token = values[KEY_WS_TOKEN],
            userId = values[KEY_USER_ID]?.toIntOrNull()?.takeIf { it != USER_ID_DEFAULT },
            passports = values[KEY_PENDING_PASSPORTS]
        )
    }
}

/**
 * Pending SSO passports stored as `passport|createdAtMillis` lines.
 * Entries older than [TTL_MS] (or with an invalid or future timestamp) are discarded on read.
 */
internal object PendingPassports {
    const val TTL_MS = 10 * 60_000L
    const val MAX_ENTRIES = 8

    /** One pending passport and when it was created. */
    data class Entry(val passport: String, val createdAtMs: Long)

    /** Entries in [raw] that are well-formed and younger than [TTL_MS] at [nowMs]. */
    fun parse(raw: String?, nowMs: Long): List<Entry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val passport = line.substringBefore('|').trim()
            val createdAt = line.substringAfter('|', "").trim().toLongOrNull()
            if (passport.isEmpty() || createdAt == null) return@mapNotNull null
            val age = nowMs - createdAt
            if (age < 0 || age >= TTL_MS) null else Entry(passport, createdAt)
        }
    }

    /** Adds [passport] (replacing an equal one) and keeps only the newest [MAX_ENTRIES]. */
    fun add(entries: List<Entry>, passport: String, nowMs: Long): List<Entry> =
        (entries.filterNot { it.passport == passport } + Entry(passport, nowMs)).takeLast(MAX_ENTRIES)

    /** Inverse of [parse] for the stored text. */
    fun serialize(entries: List<Entry>): String = entries.joinToString("\n") { "${it.passport}|${it.createdAtMs}" }
}
