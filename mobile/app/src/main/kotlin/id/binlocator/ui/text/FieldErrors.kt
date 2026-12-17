package id.binlocator.ui.text

import id.binlocator.domain.error.DomainError

/**
 * Mengambil error per field dari `Validation.fields` / `Conflict.fields` (key = nama field di request)
 * dan memetakannya ke enum field form. Field yang tidak dikenal diabaikan.
 */
fun <F> DomainError.fieldErrors(mapping: Map<String, F>): Map<F, UiText> {
    val fields = when (this) {
        is DomainError.Validation -> fields
        is DomainError.Conflict -> fields
        else -> emptyMap()
    }
    return fields.mapNotNull { (key, message) -> mapping[key]?.let { it to UiText.Dynamic(message) } }.toMap()
}
