package com.hintreader.app

import android.app.Application
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.hintreader.app.ai.Explainer
import com.hintreader.app.catalog.CatalogCovers
import com.hintreader.app.catalog.Downloads
import com.hintreader.app.data.AppDatabase
import com.hintreader.app.dictionary.BundledWordLookup
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.reader.layout.PaginationCache
import com.hintreader.app.reader.layout.ReaderFonts
import com.hintreader.app.settings.Settings
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.GutenbergCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Manual dependency container; one instance per process. */
class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.create(app)

    /**
     * Saved paginations. The key includes this install (version code + install time, so even
     * development builds with an unchanged version never reuse a stale layout) and the Android
     * build (system fonts and text engine).
     */
    val paginationCache = PaginationCache(
        File(app.filesDir, "pagination"),
        environment = app.packageManager.getPackageInfo(app.packageName, 0).let {
            "${PackageInfoCompat.getLongVersionCode(it)}-${it.lastUpdateTime}-${Build.FINGERPRINT}"
        },
    )
    val library = LibraryRepository(app, database.books(), paginationCache)
    val settings = Settings(app)

    /** "Translate" in the dictionary sheet: the AI server set up in Settings. */
    val explainer = Explainer(settings.ai)

    /** English → Russian lookup; the reader sees only the [com.hintreader.dict.WordLookup] interface. */
    val wordLookup = BundledWordLookup(app).also { lookup ->
        // Install and open the dictionary early, so the first lookup in a book is fast.
        CoroutineScope(Dispatchers.IO).launch { lookup.prepare() }
    }

    /** Free books online; nothing is asked of the site until the reader opens "Find books". */
    val catalog: Catalog = GutenbergCatalog(
        // The site's terms ask apps to name themselves and give an address.
        userAgent = "HintReader/${app.packageManager.getPackageInfo(app.packageName, 0).versionName} (+https://github.com/SergeevPavel/HintReader)",
    )
    val catalogCovers = CatalogCovers(catalog, File(app.cacheDir, "catalog-covers"))
    val downloads = Downloads(catalog, File(app.cacheDir, "downloads"), CoroutineScope(SupervisorJob() + Dispatchers.IO), library::import)

    /** Outlives screens: for writes that must finish after a screen closes (reading position). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
}

class HintReaderApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        ReaderFonts.init(this)
        container = AppContainer(this)
    }
}
