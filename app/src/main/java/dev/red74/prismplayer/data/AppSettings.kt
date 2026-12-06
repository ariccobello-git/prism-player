package dev.red74.prismplayer.data

import android.content.Context
import dev.red74.prismplayer.player.AspectMode

/** Non-sensitive preferences (currently the chosen video format). Playlist data never goes here. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("prism_settings", Context.MODE_PRIVATE)

    var aspectMode: AspectMode
        get() = AspectMode.fromName(prefs.getString(KEY_ASPECT, null))
        set(value) {
            prefs.edit().putString(KEY_ASPECT, value.name).apply()
        }

    /** Favourite keys (see [FavoriteKey]): hashes only, never playlist URLs. */
    var favorites: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()
        set(value) {
            prefs.edit().putStringSet(KEY_FAVORITES, value.toSet()).apply()
        }

    /** Contents the provider could not deliver (see [Availability]): hash keys and the time of the failure. */
    var unavailable: Map<String, Long>
        get() = Availability.decode(prefs.getStringSet(KEY_UNAVAILABLE, emptySet()).orEmpty())
        set(value) {
            prefs.edit().putStringSet(KEY_UNAVAILABLE, Availability.encode(value)).apply()
        }

    /** Package names of the apps pinned on the Shortcuts page, in the order the user added them. */
    var shortcuts: List<String>
        get() = Shortcuts.decode(prefs.getString(KEY_SHORTCUTS, null))
        set(value) {
            prefs.edit().putString(KEY_SHORTCUTS, Shortcuts.encode(value)).apply()
        }

    /** The last words searched for on the search page (see [RecentSearches]). */
    var recentSearches: List<String>
        get() = RecentSearches.decode(prefs.getString(KEY_RECENT_SEARCHES, null))
        set(value) {
            prefs.edit().putString(KEY_RECENT_SEARCHES, RecentSearches.encode(value)).apply()
        }

    /** When the app last read GitHub's list of releases (the automatic check runs at every start). */
    var lastUpdateCheck: Long
        get() = prefs.getLong(KEY_UPDATE_CHECK, 0L)
        set(value) {
            prefs.edit().putLong(KEY_UPDATE_CHECK, value).apply()
        }

    /** How the viewer arranged the live channels of one list (see [ChannelPrefs]): names and hashed keys only. */
    fun channelPrefs(playlistId: String): ChannelPrefs = ChannelPrefs.decode(prefs.getString(KEY_CHANNEL_PREFS + playlistId, null))

    fun setChannelPrefs(playlistId: String, value: ChannelPrefs) {
        val editor = prefs.edit()
        if (value.isEmpty) editor.remove(KEY_CHANNEL_PREFS + playlistId) else editor.putString(KEY_CHANNEL_PREFS + playlistId, value.encode())
        editor.apply()
    }

    private companion object {
        const val KEY_CHANNEL_PREFS = "channel_prefs_"
        const val KEY_UPDATE_CHECK = "last_update_check"
        const val KEY_SHORTCUTS = "shortcuts"
        const val KEY_RECENT_SEARCHES = "recent_searches"

        const val KEY_FAVORITES = "favorites"
        const val KEY_UNAVAILABLE = "unavailable"
        const val KEY_ASPECT = "aspect_mode"
    }
}
