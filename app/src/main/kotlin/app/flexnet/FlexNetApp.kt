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
    val http: OkHttpClient = run {
        val raw = OkHttpClient.Builder().build()
        val dohUrl = ("https://cloudflare-dns.com" + "/dns-query").toHttpUrl()
        val cf = DnsOverHttps.Builder()
            .client(raw)
            .url(dohUrl)
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .build()
        raw.newBuilder()
            .dns(cf)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

            init {
        runCatching {
            val classes = listOf(
                "com.lagradost.cloudstream3.MainAPIKt",
                "com.lagradost.cloudstream3.AcraApplication",
                "com.lagradost.cloudstream3.CloudStreamApp"
            )
            for (className in classes) {
                val clazz = runCatching { Class.forName(className) }.getOrNull() ?: continue
                // Tìm tất cả biến hoặc hàm trả về đối tượng NiceHttp Requests
                clazz.declaredFields.forEach { field ->
                    field.isAccessible = true
                    val obj = runCatching { field.get(null) }.getOrNull()
                    if (obj != null && obj.javaClass.name.contains("Requests")) {
                        obj.javaClass.getMethod("setBaseClient", OkHttpClient::class.java).invoke(obj, http)
                    }
                }
                clazz.declaredMethods.forEach { method ->
                    if (method.parameterCount == 0 && method.returnType.name.contains("Requests")) {
                        method.isAccessible = true
                        val obj = runCatching { method.invoke(null) }.getOrNull()
                        if (obj != null) {
                            obj.javaClass.getMethod("setBaseClient", OkHttpClient::class.java).invoke(obj, http)
                        }
                    }
                }
            }
        }.onFailure { it.printStackTrace() }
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
