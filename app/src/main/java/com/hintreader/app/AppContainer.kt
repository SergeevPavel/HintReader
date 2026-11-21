package com.hintreader.app

import android.app.Application
import com.hintreader.app.data.AppDatabase
import com.hintreader.app.library.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container; one instance per process. */
class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.create(app)
    val library = LibraryRepository(app, database.books())

    /** Outlives screens: for writes that must finish after a screen closes (reading position). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
}

class HintReaderApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
