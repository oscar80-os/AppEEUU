package com.example

import android.app.Application
import com.example.data.ObraSeguraRepository
import com.example.data.local.CourseRepository
import com.example.data.local.ObraSeguraDatabase
import com.example.data.local.PreferencesRepository

class AppContainer(application: Application) {
    private val database by lazy { ObraSeguraDatabase.getInstance(application) }
    private val preferences by lazy { PreferencesRepository(application) }
    private val courseRepository by lazy { CourseRepository(application) }

    val repository: ObraSeguraRepository by lazy {
        ObraSeguraRepository(
            context = application,
            workerDao = database.workerDao(),
            recordDao = database.trainingRecordDao(),
            preferences = preferences,
            courseRepository = courseRepository,
        )
    }
}

class ObraSeguraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
