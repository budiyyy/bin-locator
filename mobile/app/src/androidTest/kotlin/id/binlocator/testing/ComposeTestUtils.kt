package id.binlocator.testing

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.test.platform.app.InstrumentationRegistry

/** Teks dari strings.xml aplikasi. */
fun str(@StringRes id: Int, vararg args: Any): String =
    InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

/** Node ditandai error (TextField `isError = true`). */
val hasError: SemanticsMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
