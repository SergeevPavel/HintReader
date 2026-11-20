package com.bookreader.app

import android.app.Application
import com.bookreader.app.data.AppDatabase
import com.bookreader.app.library.LibraryRepository

/** Manual dependency container; one instance per process. */
class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.create(app)
    val library = LibraryRepository(app, database.books())
}

class BookReaderApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
