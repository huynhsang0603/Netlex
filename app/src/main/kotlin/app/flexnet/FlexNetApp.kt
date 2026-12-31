package app.flexnet

import android.app.Application
import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import app.flexnet.api.MediaDetails
import app.flexnet.api.MediaItem
import app.flexnet.data.ProfileStore
import app.flexnet.data.itemKey
import app.flexnet.ext.ExtensionManager
import app.flexnet.skip.SkipService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
// Thêm các dòng import này dưới dòng import okhttp3.OkHttpClient:
import android.util.Log
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress

class FlexNetApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        // CloudStream extensions read the context for storage, WebView and toasts.
        com.lagradost.cloudstream3.CloudStreamApp.context = this
        graph = AppGraph(this)
    }
}

class AppGraph(context: Context) {
    private val cfDns: Dns = run {
        val raw = OkHttpClient.Builder().build()
        val dohUrl = ("https://cloudflare-dns.com" + "/dns-query").toHttpUrl()
        DnsOverHttps.Builder()
            .client(raw)
            .url(dohUrl)
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .build()
    }

    val http: OkHttpClient = OkHttpClient.Builder()
        .dns(cfDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    init {
        runCatching {
            val candidateClasses = listOf(
                "com.lagradost.cloudstream3.AcraApplication",
                "com.lagradost.cloudstream3.CloudStreamApp",
                "com.lagradost.cloudstream3.MainAPIKt",
                "com.lagradost.cloudstream3.APIHolder",
                "com.lagradost.cloudstream3.utils.NetworkHelperKt"
            )
            var foundCount = 0
            for (clsName in candidateClasses) {
                val cls = runCatching { Class.forName(clsName) }.getOrNull() ?: continue
                // Quét cả static fields và Companion fields
                val targets = mutableListOf<Any?>(null)
                runCatching {
                    val comp = cls.getDeclaredField("Companion").apply { isAccessible = true }.get(null)
                    if (comp != null) targets.add(comp)
                }
                for (target in targets) {
                    val targetCls = target?.javaClass ?: cls
                    targetCls.declaredFields.forEach { f ->
                        f.isAccessible = true
                        val value = runCatching { f.get(target) }.getOrNull()
                        if (value != null && value.javaClass.name == "com.lagradost.nicehttp.Requests") {
                            value.javaClass.getMethod("setBaseClient", OkHttpClient::class.java).invoke(value, http)
                            value.javaClass.declaredFields.forEach { df ->
                                df.isAccessible = true
                                if (df.type == Dns::class.java) df.set(value, cfDns)
                                else if (List::class.java.isAssignableFrom(df.type) && df.name.contains("dns", true)) {
                                    df.set(value, listOf(cfDns))
                                }
                            }
                            foundCount++
                            Log.d("FlexNetDoH", "THANH CONG: Da gan DoH vao ${targetCls.simpleName}.${f.name}")
                        }
                    }
                }
            }
            if (foundCount == 0) Log.e("FlexNetDoH", "Chua tim thay Requests trong danh sach lop")
        }.onFailure {
            Log.e("FlexNetDoH", "Loi Reflection DoH", it)
        }
    }



    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)



    /** Optional TheIntroDB API key (higher rate limits). Shared by all profiles. */
    val theIntroDbKey = MutableStateFlow(prefs.getString("tidb_key", "").orEmpty())

    fun setTheIntroDbKey(key: String) {
        theIntroDbKey.value = key
        prefs.edit().putString("tidb_key", key).apply()
    }

    val profiles = ProfileStore(context.filesDir)
    val extensions = ExtensionManager(context, http)
    val skip = SkipService(http) { theIntroDbKey.value }
    val metadata = app.flexnet.meta.MetadataService(http)
    val cache = MediaCache(this)

    /** The "Who's watching?" screen is shown on every app start. */
    var profilePickedThisSession = false

    /** The startup logo animation plays once per app start. */
    var introPlayedThisSession = false
    val introEnabled = MutableStateFlow(prefs.getBoolean("intro", true))

    fun setIntroEnabled(on: Boolean) {
        introEnabled.value = on
        prefs.edit().putBoolean("intro", on).apply()
    }
}

/** Remembers the items the UI has shown, so screens can be opened by key. */
class MediaCache(private val graph: AppGraph) {
    private val items = ConcurrentHashMap<String, MediaItem>()
    private val details = ConcurrentHashMap<String, MediaDetails>()

    fun put(item: MediaItem): String = itemKey(item).also { items[it] = item }

    fun item(key: String): MediaItem? = items[key]
        ?: graph.profiles.data.value.let { d ->
            d.history.firstOrNull { it.key == key }?.item ?: d.myList.firstOrNull { itemKey(it) == key }
        }

    suspend fun details(key: String): MediaDetails {
        details[key]?.let { return it }
        val item = item(key) ?: error("This title is no longer available")
        graph.extensions.loading.first { !it }
        val provider = graph.extensions.provider(item.providerId)
            ?: error("The extension for this title is not installed or is disabled")
        val d = provider.details(item).let { it.copy(item = it.item.copy(providerId = provider.id)) }
            .let { if (graph.profiles.data.value.settings.imdbMetadata) graph.metadata.enrich(it) else it }
        details[key] = d
        return d
    }
}

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("No AppGraph") }
