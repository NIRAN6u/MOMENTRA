package com.example.ui.viewmodel

import android.content.Context
import com.example.ai.AiAnalysisService
import com.example.ai.HighlightOrchestrator
import com.example.data.local.MomentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.MomentraRepository
import com.example.media.Media3ExportEngine

/**
 * Simple constructor-injected dependency container (avoids heavy DI framework overhead).
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val database: MomentraDatabase = MomentraDatabase.getInstance(appContext)
    val repository: MomentraRepository = MomentraRepository(database.momentraDao())
    val preferences: PreferencesRepository = PreferencesRepository(appContext)
    val aiService: AiAnalysisService = AiAnalysisService()
    val orchestrator: HighlightOrchestrator = HighlightOrchestrator(appContext, repository, aiService)
    val exportEngine: Media3ExportEngine = Media3ExportEngine(appContext, repository)
}
