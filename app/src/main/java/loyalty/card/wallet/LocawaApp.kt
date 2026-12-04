package loyalty.card.wallet

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy

class LocawaApp :
    Application(),
    SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, 0.2).build()
            }
            // Every image is a local file; a disk cache would only duplicate them.
            .diskCache { null }
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
}
