package id.binlocator.data.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * DataStore di memori untuk test JVM. DataStore berbasis file gagal me-rename file sementara
 * di Windows saat test, jadi perilaku penyimpanan diuji lewat API DataStore yang sama tanpa file.
 */
class InMemoryPreferencesDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        mutex.withLock {
            val updated = transform(state.value).toPreferences()
            state.value = updated
            updated
        }
}

@Suppress("UNUSED_PARAMETER")
fun testDataStore(tmp: org.junit.rules.TemporaryFolder? = null): DataStore<Preferences> = InMemoryPreferencesDataStore()
