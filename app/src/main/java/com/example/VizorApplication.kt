package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.PreferencesRepository
import com.example.data.VizorRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VizorApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val repository: VizorRepository by lazy {
        VizorRepository(
            context = this,
            dao = database.vizorDao(),
            prefs = preferencesRepository
        )
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
