package id.binlocator.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import id.binlocator.data.mapper.toDomain
import id.binlocator.data.mapper.toDto
import id.binlocator.data.remote.dto.SessionDto
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.SessionSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Menyimpan sesi (token + user) di DataStore Preferences. Status "berakhir" hanya di memori. */
@Singleton
class SessionDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val expired = MutableStateFlow(false)

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var loaded = false

    fun observe(): Flow<SessionSnapshot> =
        dataStore.data.map { it[KEY_SESSION]?.let(::decode) }
            .combine(expired) { session, isExpired -> SessionSnapshot(session, expired = session == null && isExpired) }

    suspend fun currentToken(): String? {
        if (!loaded) {
            cachedToken = dataStore.data.first()[KEY_SESSION]?.let(::decode)?.token
            loaded = true
        }
        return cachedToken
    }

    suspend fun save(session: Session) {
        dataStore.edit { it[KEY_SESSION] = json.encodeToString(SessionDto.serializer(), session.toDto()) }
        cachedToken = session.token
        loaded = true
        expired.value = false
    }

    suspend fun update(transform: (Session) -> Session) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_SESSION]?.let(::decode) ?: return@edit
            prefs[KEY_SESSION] = json.encodeToString(SessionDto.serializer(), transform(current).toDto())
        }
    }

    suspend fun clear(expired: Boolean = false) {
        dataStore.edit { it.remove(KEY_SESSION) }
        cachedToken = null
        loaded = true
        this.expired.value = expired
    }

    private fun decode(raw: String): Session? =
        runCatching { json.decodeFromString(SessionDto.serializer(), raw).toDomain() }.getOrNull()

    private companion object {
        val KEY_SESSION = stringPreferencesKey("session")
    }
}
