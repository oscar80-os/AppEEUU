package com.example

import android.app.Application
import com.example.data.ObraSeguraRepository
import com.example.data.local.CourseRepository
import com.example.data.local.ObraSeguraDatabase
import com.example.data.local.PreferencesRepository

class AppContainer(application: Application) {
    private val preferences by lazy { PreferencesRepository(application) }
    private val courseRepository by lazy { CourseRepository(application) }

    val repository: ObraSeguraRepository by lazy {
        val db = ObraSeguraDatabase.getInstance(application)
        ObraSeguraRepository(
            context = application,
            workerDao = db.workerDao(),
            sessionDao = db.trainingSessionDao(),
            preferences = preferences,
            courseRepository = courseRepository,
            database = db,
        )
    }
}

class ObraSeguraApp : Application() {
    lateinit var container: AppContainer
        private set

    @Volatile
    var pendingRestoreNoticeName: String? = null

    override fun onCreate() {
        super.onCreate()
        com.example.util.BackupHelper.recoverIncompleteRestoreIfNeeded(this)
        container = AppContainer(this)
    }

    fun rebuildContainer() {
        container = AppContainer(this)
    }

    fun consumePendingRestoreNoticeName(): String? {
        val current = pendingRestoreNoticeName
        pendingRestoreNoticeName = null
        return current
    }
}
