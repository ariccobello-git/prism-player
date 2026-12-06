package dev.red74.prismplayer

import android.app.Application
import android.content.Context
import androidx.media3.common.util.Log as MediaLog
import coil.ImageLoader
import coil.ImageLoaderFactory
import dev.red74.prismplayer.data.AppSettings
import dev.red74.prismplayer.data.CatalogStore
import dev.red74.prismplayer.data.CatchUpMarks
import dev.red74.prismplayer.data.ContentInfo
import dev.red74.prismplayer.data.KeystoreKeyProvider
import dev.red74.prismplayer.data.PlaylistFetcher
import dev.red74.prismplayer.data.PlaylistStore
import dev.red74.prismplayer.data.ProviderImages
import dev.red74.prismplayer.data.SecureBox
import dev.red74.prismplayer.data.SymbolGlyphs
import dev.red74.prismplayer.data.TextCleaner
import dev.red74.prismplayer.data.SportPrefsStore
import dev.red74.prismplayer.data.Taste
import dev.red74.prismplayer.data.WatchProgress
import dev.red74.prismplayer.player.BufferPref
import dev.red74.prismplayer.player.FrameRatePref
import dev.red74.prismplayer.reminders.ReminderStore
import dev.red74.prismplayer.pairing.PairingManager
import java.io.File
import okhttp3.OkHttpClient

class PrismApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // The player's own messages can carry stream addresses (with the list's credentials): keep them out of
        // the system log, where other tools could read them. Nothing is formatted either, so it costs nothing.
        MediaLog.setLogLevel(MediaLog.LOG_LEVEL_OFF)
        // Every emoji is drawn with the font inside the app (loaded in the background), not the TV's older one.
        androidx.emoji2.text.EmojiCompat.init(androidx.emoji2.bundled.BundledEmojiCompatConfig(this))
        // List names keep their symbols and emoji. A symbol the TV's fonts lack is drawn with the app's symbol
        // fonts (SymbolGlyphs); only one no font has is simplified to its letter or dropped.
        val glyphs = android.graphics.Paint()
        SymbolGlyphs.systemDraws = { text -> synchronized(glyphs) { glyphs.hasGlyph(text) } }
        TextCleaner.canDraw = { text -> SymbolGlyphs.draws(text.codePointAt(0)) }
        container = AppContainer(this)
        WatchProgress.init(this)
        SportPrefsStore.init(this)
        dev.red74.prismplayer.data.ParentalPin.init(this)
        Taste.init(this)
        FrameRatePref.init(this)
        BufferPref.init(this)
        dev.red74.prismplayer.player.FrameMeter.init(this)
        ContentInfo.init(this)
        CatchUpMarks.init(this)
        ReminderStore.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { OkHttpClient.Builder().addInterceptor(ProviderImages).build() }
        .build()
}

/** Hand-wired dependencies; small enough that a DI framework would only add weight. */
class AppContainer(context: Context) {
    private val keys = KeystoreKeyProvider()

    // noBackupFilesDir: excluded from backups and device-to-device transfer.
    val playlistStore = PlaylistStore(
        file = File(context.noBackupFilesDir, "playlists.bin"),
        box = SecureBox(keys::getOrCreateKey),
    )
    /** The same lists as small databases, read a page at a time, so even a very big list opens at once. */
    val catalogStore = CatalogStore(File(context.noBackupFilesDir, "lists"), keys::getOrCreateKey)
    /** What list renewals took away, kept 7 days (names and groups only). */
    val removedStore = dev.red74.prismplayer.data.RemovedStore(File(context.noBackupFilesDir, "removed.db"))
    /** The featured events of each list, kept so "In evidenza" shows at once at the next opening. */
    val highlightsStore = dev.red74.prismplayer.data.HighlightsStore(File(context.noBackupFilesDir, "highlights"), SecureBox(keys::getOrCreateKey))
    val fetcher = PlaylistFetcher()
    val pairingManager = PairingManager()
    val settings = AppSettings(context)
}
