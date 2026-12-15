package com.example

import android.app.Application
import com.example.data.local.PrBotDatabase
import com.example.data.repository.BotHistoryRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.RulesLoader
import com.example.engine.BotCoordinator
import com.example.engine.BrowserManager
import com.example.engine.OcrAnalyzer
import com.example.engine.PerformanceMonitor

class PrBotApplication : Application() {

    lateinit var database: PrBotDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var historyRepository: BotHistoryRepository
        private set
    lateinit var coordinator: BotCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        database = PrBotDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        historyRepository = BotHistoryRepository(
            taskDao = database.taskHistoryDao(),
            profileDao = database.profileVerificationDao(),
            logDao = database.botLogDao()
        )
        val ocrAnalyzer = OcrAnalyzer()
        val performanceMonitor = PerformanceMonitor(ocrAnalyzer)
        val browserManager = BrowserManager()
        val rulesLoader = RulesLoader(this)

        coordinator = BotCoordinator(
            appContext = this,
            preferencesRepository = preferencesRepository,
            historyRepository = historyRepository,
            rulesLoader = rulesLoader,
            browserManager = browserManager,
            ocrAnalyzer = ocrAnalyzer,
            performanceMonitor = performanceMonitor
        )
    }
}
