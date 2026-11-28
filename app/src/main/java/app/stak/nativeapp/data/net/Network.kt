package app.stak.nativeapp.data.net
import android.content.Context
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import app.stak.nativeapp.data.StakLog

/**
 * One connection pool and dispatcher for the whole app. Service clients are
 * derived with newBuilder(), so timeouts and headers differ but sockets, DNS
 * results, TLS sessions and threads are shared.
 */
object HttpNetwork {
    @Volatile private var cacheRoot: File? = null

    fun install(context: Context) {
        if (cacheRoot == null) cacheRoot = File(context.cacheDir, "http")
    }

    val base: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .dispatcher(Dispatcher().apply {
                maxRequests = 24
                maxRequestsPerHost = 8
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val started = System.nanoTime() / 1_000_000
                try {
                    val response = chain.proceed(chain.request())
                    val elapsed = System.nanoTime() / 1_000_000 - started
                    StakLog.d("net", "${response.code} ${chain.request().url.host}${chain.request().url.encodedPath} ${elapsed}ms")
                    response
                } catch (error: java.io.IOException) {
                    StakLog.e("net", "${chain.request().url.host}${chain.request().url.encodedPath} failed", error)
                    throw error
                }
            }
            .build()
    }

    /** Metadata providers: shared client plus a 10-minute disk cache for successful GETs. */
    val provider: OkHttpClient by lazy {
        val builder = base.newBuilder()
        val root = cacheRoot
        if (root != null) builder.cache(Cache(File(root, "provider"), 32L * 1024 * 1024))
        builder.addNetworkInterceptor { chain ->
            val request = chain.request()
            val response = chain.proceed(request)
            if (request.method == "GET" && response.isSuccessful && request.url.host.endsWith("themoviedb.org")) {
                response.newBuilder()
                    .header("Cache-Control", "public, max-age=600")
                    .removeHeader("Pragma")
                    .build()
            } else response
        }.build()
    }

    val jellyfin: OkHttpClient by lazy {
        base.newBuilder()
            .followRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun derived(block: OkHttpClient.Builder.() -> Unit): OkHttpClient = base.newBuilder().apply(block).build()
}
