package app.anyware

import android.app.Application
import android.content.Context
import app.anyware.core.net.IpGeoClient
import app.anyware.core.net.JustWatchClient
import app.anyware.core.net.TmdbClient
import app.anyware.core.net.WikidataClient
import app.anyware.launcher.InstalledApps
import app.anyware.launcher.PlaybackLauncher
import app.anyware.peers.PeerHub
import app.anyware.vpn.ConfigStore
import app.anyware.vpn.WireGuardVpnController

class AnyWareApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** App-wide services, wired by hand. */
class AppContainer(context: Context) {
    val settings = Settings(context)
    val report = ReportStore(context)
    val configs = ConfigStore(context)
    val vpn = WireGuardVpnController(context, configs)
    val tmdb = TmdbClient { settings.tmdbKey }
    val peers = PeerHub(context, deviceId(context), configs, vpn).also { it.start() }
    val wikidata = WikidataClient()
    val justWatch = JustWatchClient()
    val ipGeo = IpGeoClient()
    val installedApps = InstalledApps(context)
    val launcher = PlaybackLauncher(context)
}

/** A random id for this device. */
private fun deviceId(context: Context): String {
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    return prefs.getString("deviceId", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("deviceId", it).apply() }
}

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The TMDB key to use. */
    var tmdbKey: String?
        get() = savedTmdbKey ?: BuildConfig.TMDB_KEY.ifBlank { null }
        set(v) = prefs.edit().putString("tmdbKey", v?.trim()).apply()

    private val savedTmdbKey: String? get() = prefs.getString("tmdbKey", null)?.ifBlank { null }

    /** Where the TMDB key comes from. */
    val tmdbKeySource: String
        get() = when {
            savedTmdbKey != null -> "saved"
            BuildConfig.TMDB_KEY.isNotBlank() -> "built in"
            else -> "not set"
        }

    /** Home country code. */
    var homeCountry: String?
        get() = prefs.getString("homeCountry", null)?.ifBlank { null }
        set(v) = prefs.edit().putString("homeCountry", v?.trim()?.uppercase()).apply()

    var audioLang: String
        get() = prefs.getString("audioLang", "en") ?: "en"
        set(v) = prefs.edit().putString("audioLang", v.trim().lowercase()).apply()

    /** VPN auto-off time in minutes. */
    var vpnTimerMinutes: Int
        get() = prefs.getInt("vpnTimerMinutes", 240)
        set(v) = prefs.edit().putInt("vpnTimerMinutes", v).apply()

    /** When the tunnel turns itself off. */
    var vpnOffAt: Long
        get() = prefs.getLong("vpnOffAt", 0L)
        set(v) = prefs.edit().putLong("vpnOffAt", v).apply()

    companion object {
        /** Auto-off choices in minutes. */
        val VPN_TIMER_CHOICES = listOf(60, 120, 240, 480, 0)
    }
}
