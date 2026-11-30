package dev.red74.prismplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.red74.prismplayer.R
import dev.red74.prismplayer.data.ParentalPin

/**
 * The app's own settings, kept off the Home so the Home is about the playlists: language and look, updates,
 * parental PIN and key sounds. The cursor starts on "Check for updates", the item asked for most often here.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    onCheckUpdates: () -> Unit,
    onUpdates: () -> Unit,
    onPin: () -> Unit,
) {
    val context = LocalContext.current
    val language = remember { Appearance.currentLanguage(context) }
    val languageFocus = remember { Appearance.languages.associateWith { FocusRequester() } }
    val firstFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    var muted by remember { mutableStateOf(UiSounds.muted) }

    BackHandler(enabled = true) {
        UiSounds.play(UiSounds.Kind.BACK)
        onBack()
    }
    RequestFocusOnEnter(firstFocus)
    LaunchedEffect(Unit) {
        // After a language change the window restarts on this page: the cursor returns to the chosen language.
        val code = Appearance.languageToFocus ?: return@LaunchedEffect
        Appearance.languageToFocus = null
        // Other first-focus requests of the new window land in the first frames: ask again for a few frames.
        repeat(12) {
            withFrameNanos { }
            runCatching { languageFocus[code]?.requestFocus() }
        }
    }

    PrismBackground {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassPanel(Modifier.widthIn(max = 720.dp)) {
                Column(
                    Modifier
                        .verticalScroll(scroll)
                        .padding(40.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PrismText(text = stringResource(R.string.settings_title), size = 34.sp, weight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    // Fixed-height row that never scrolls the page while the cursor moves between the languages.
                    Row(
                        Modifier.fillMaxWidth().stillRow(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (code in Appearance.languages) {
                            LanguageChip(
                                focusRequester = languageFocus[code],
                                modifier = Modifier.focusMemory("lang:$code"),
                                language = code,
                                selected = language == code,
                                onClick = {
                                    if (code != language) {
                                        Appearance.saveLanguage(context, code)
                                        Appearance.languageToFocus = code
                                        (context as? android.app.Activity)?.recreate()
                                    }
                                },
                            )
                        }
                        GlassButton(
                            text = stringResource(R.string.action_appearance),
                            onClick = onAppearance,
                            modifier = Modifier.weight(1f).focusMemory("appearance"),
                        )
                    }
                    GlassButton(
                        text = stringResource(R.string.action_check_updates),
                        onClick = onCheckUpdates,
                        focusRequester = firstFocus,
                        modifier = Modifier.fillMaxWidth().focusMemory("check_updates"),
                    )
                    GlassButton(
                        text = stringResource(R.string.action_updates),
                        subtitle = stringResource(R.string.settings_updates_hint),
                        onClick = onUpdates,
                        modifier = Modifier.fillMaxWidth().focusMemory("updates"),
                    )
                    GlassButton(
                        text = stringResource(R.string.action_pin),
                        subtitle = stringResource(if (ParentalPin.isSet) R.string.pin_on else R.string.pin_off),
                        onClick = onPin,
                        modifier = Modifier.fillMaxWidth().focusMemory("pin"),
                    )
                    GlassButton(
                        text = stringResource(if (muted) R.string.sound_off else R.string.sound_on),
                        onClick = {
                            muted = !muted
                            UiSounds.setMuted(muted)
                            if (!muted) UiSounds.play(UiSounds.Kind.SELECT)
                        },
                        modifier = Modifier.fillMaxWidth().focusMemory("sound"),
                    )
                }
            }
        }
    }
}
