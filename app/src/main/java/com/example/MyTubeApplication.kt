package com.example

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.MyTubeDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.ApiKeyProvider
import com.example.data.remote.YouTubeApiService
import com.example.data.remote.YouTubeRepository
import com.example.data.repository.LibraryRepository
import com.example.data.repository.MyTubeFirestoreRepository
import com.example.domain.RecommendationEngine
import com.example.domain.RelatedVideosEngine
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val database: MyTubeDatabase = MyTubeDatabase.getInstance(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val apiKeyProvider: ApiKeyProvider = ApiKeyProvider()
    val firestoreRepository: MyTubeFirestoreRepository = MyTubeFirestoreRepository(context)

    private val moshi: Moshi = Moshi.Builder().build()

    private val appContext: Context = context.applicationContext

    private val signingCertSha1: String? by lazy {
        runCatching {
            val pm = appContext.packageManager
            val signatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    appContext.packageName,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return@runCatching null
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(
                    appContext.packageName,
                    android.content.pm.PackageManager.GET_SIGNATURES
                )
                @Suppress("DEPRECATION")
                info.signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return@runCatching null
            val digest = java.security.MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private val androidAppIdentityInterceptor = okhttp3.Interceptor { chain ->
        val original = chain.request()
        // Only attach Android app identity headers to Google APIs for key restriction verification
        val enriched = if (original.url.host.equals("www.googleapis.com", ignoreCase = true)) {
            original.newBuilder().apply {
                header("X-Android-Package", appContext.packageName)
                signingCertSha1?.let { sha1 ->
                    header("X-Android-Cert", sha1)
                }
            }.build()
        } else {
            original
        }
        chain.proceed(enriched)
    }

    private val safeLoggingInterceptor = HttpLoggingInterceptor { message ->
        // Redact API keys, auth tokens, and signing cert headers so secrets are never written to Logcat
        val redacted = message
            .replace(Regex("key=[^&\\s]+"), "key=REDACTED")
            .replace(Regex("(access_token|id_token|token)=[^&\\s]+", RegexOption.IGNORE_CASE), "$1=REDACTED")
            .replace(Regex("(?i)(authorization|cookie|set-cookie|x-android-cert):.*"), "$1: REDACTED")
        android.util.Log.d("MyTubeNet", redacted)
    }.apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
        else HttpLoggingInterceptor.Level.NONE
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .addInterceptor(androidAppIdentityInterceptor)
        .addInterceptor(safeLoggingInterceptor)
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/youtube/v3/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val apiService: YouTubeApiService = retrofit.create(YouTubeApiService::class.java)

    val youTubeRepository: YouTubeRepository = YouTubeRepository(
        apiService = apiService,
        apiKeyProvider = apiKeyProvider,
        videoCacheDao = database.videoCacheDao(),
        apiResponseCacheDao = database.apiResponseCacheDao(),
        preferencesRepository = preferencesRepository,
        moshi = moshi,
        okHttpClient = okHttpClient
    )

    val libraryRepository: LibraryRepository = LibraryRepository(
        watchHistoryDao = database.watchHistoryDao(),
        savedVideoDao = database.savedVideoDao(),
        searchHistoryDao = database.searchHistoryDao(),
        personalizationDao = database.personalizationDao()
    )

    val recommendationEngine: RecommendationEngine = RecommendationEngine(
        personalizationDao = database.personalizationDao(),
        watchHistoryDao = database.watchHistoryDao()
    )

    val relatedVideosEngine: RelatedVideosEngine = RelatedVideosEngine(
        youTubeRepository = youTubeRepository,
        personalizationDao = database.personalizationDao()
    )
}

class MyTubeApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        // Memory & disk cache tuned for smooth scrolling on older/low-RAM devices
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("mytube_thumbnails"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .crossfade(200)
            .respectCacheHeaders(true)
            .build()
    }
}
