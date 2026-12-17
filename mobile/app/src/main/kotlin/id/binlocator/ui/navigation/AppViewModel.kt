package id.binlocator.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.binlocator.domain.model.SessionState
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.RefreshSessionUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keadaan sesi global (tech.md §4.7): menentukan layar awal, kembali ke Login saat sesi berakhir (401),
 * dan menampilkan menu admin hanya untuk admin.
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    observeSession: ObserveSessionUseCase,
    private val refreshSession: RefreshSessionUseCase,
) : ViewModel() {

    val session: StateFlow<SessionState> = observeSession()
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Loading)

    init {
        // Token tersimpan langsung dipakai (AC-F1-07); data user (mis. peran) diperbarui di latar belakang.
        viewModelScope.launch {
            if (session.first { it != SessionState.Loading } is SessionState.LoggedIn) refreshSession()
        }
    }
}
