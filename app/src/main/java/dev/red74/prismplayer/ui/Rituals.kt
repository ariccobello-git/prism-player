package dev.red74.prismplayer.ui

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import dev.red74.prismplayer.BuildConfig

/**
 * When the long scenes (the 12 s opening, the 10.5 s closing) play in full. The opening is a welcome to a new
 * version: it plays once per installed build, then the app opens on its resting frame as soon as the lists are
 * ready. Anyone who switched animations off in the TV settings gets neither scene.
 */
internal object Rituals {
    private const val PREFS = "prism_rituals"
    private const val KEY_INTRO_SEEN = "intro_seen_build"

    /** The build the opening belongs to: a new label or a new build number plays it again. */
    private val build: String get() = BuildConfig.BUILD_LABEL + "#" + BuildConfig.VERSION_CODE

    /** True when the TV's "Animator duration scale" is off (0): the app then cuts instead of animating. */
    fun animationsOff(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

    /** True the first time this build opens (and animations are on). Marks the build as seen. */
    fun takeFullIntro(context: Context): Boolean {
        if (animationsOff(context)) return false
        val prefs = runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }.getOrNull() ?: return true
        if (prefs.getString(KEY_INTRO_SEEN, null) == build) return false
        runCatching { prefs.edit { putString(KEY_INTRO_SEEN, build) } }
        return true
    }
}
