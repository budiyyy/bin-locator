package id.binlocator.ui.navigation

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onEach

/** Hasil yang dikirim layar anak ke layar sebelumnya lewat SavedStateHandle back stack entry. */
object NavResultKeys {
    /** Int: id string resource pesan Snackbar ("Barang disimpan"). */
    const val MESSAGE = "result_message"

    /** String: barcode hasil scan untuk form barang. */
    const val BARCODE = "result_barcode"
}

/** Kembali ke layar sebelumnya sambil mengirim pesan Snackbar. */
fun NavController.popBackStackWithMessage(@StringRes message: Int) {
    previousBackStackEntry?.savedStateHandle?.set(NavResultKeys.MESSAGE, message)
    popBackStack()
}

/** Kembali ke layar sebelumnya sambil mengirim barcode hasil scan. */
fun NavController.popBackStackWithBarcode(barcode: String) {
    previousBackStackEntry?.savedStateHandle?.set(NavResultKeys.BARCODE, barcode)
    popBackStack()
}

/** Dipakai ViewModel: hasil yang dikirim layar anak, sekali per nilai (lalu dihapus). */
fun <T : Any> SavedStateHandle.consumeResults(key: String): Flow<T> =
    getStateFlow<T?>(key, null).filterNotNull().onEach { remove<T>(key) }
