package dev.red74.prismplayer.ui

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import dev.red74.prismplayer.R
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The exit screen's "Esci" button must have a short label present in every language (like "Salta" on the opening).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExitLabelTest {
    private fun inLanguage(code: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale(code)) }
        return base.createConfigurationContext(config)
    }

    @Test
    fun theExitButtonLabelIsShortAndPresentInAllThreeLanguages() {
        for (code in listOf("it", "en", "fr")) {
            val text = inLanguage(code).getString(R.string.action_exit_now)
            assertTrue("$code: the exit label is empty", text.isNotBlank())
            assertTrue("$code: '$text' is too long for a button (${text.length})", text.length <= 12)
        }
    }
}
