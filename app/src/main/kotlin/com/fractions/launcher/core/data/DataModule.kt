package com.fractions.launcher.core.data

import android.content.Context
import androidx.room.Room
import com.fractions.launcher.core.data.db.ConversationsDao
import com.fractions.launcher.core.data.db.FractionsDatabase
import com.fractions.launcher.core.data.db.Migration1To2
import com.fractions.launcher.core.data.db.RootDao
import com.fractions.launcher.core.data.db.TilesDao
import com.fractions.launcher.core.data.db.UsageDao
import com.fractions.launcher.core.data.db.WebCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/** Lives as long as the process. Use it for writes that must finish when a screen closes. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

/** The weather is the only thing we use the internet for. The network security configuration of the app says the same. */
internal fun isWeatherHost(host: String): Boolean = host == WEATHER_HOST || host.endsWith(".$WEATHER_HOST")

private const val WEATHER_HOST = "open-meteo.com"

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton @AppScope
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): FractionsDatabase =
        Room.databaseBuilder(context, FractionsDatabase::class.java, "fractions.db").addMigrations(Migration1To2).build()

    @Provides fun tiles(db: FractionsDatabase): TilesDao = db.tiles()
    @Provides fun usage(db: FractionsDatabase): UsageDao = db.usage()
    @Provides fun root(db: FractionsDatabase): RootDao = db.root()
    @Provides fun conversations(db: FractionsDatabase): ConversationsDao = db.conversations()
    @Provides fun webCache(db: FractionsDatabase): WebCacheDao = db.webCache()

    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Provides @Singleton
    fun http(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            if (!isWeatherHost(chain.request().url.host)) throw IOException("Only the weather service may be asked")
            chain.proceed(chain.request())
        }
        .build()
}
