package com.tinyflow.app

import android.app.Application
import com.tinyflow.app.asr.TinyAsrEngine
import com.tinyflow.app.data.AppPreferences
import com.tinyflow.app.data.NotesRepository
import com.tinyflow.app.models.ModelManager
import com.tinyflow.app.service.DictationController

class TinyFlowApp : Application() {
    lateinit var preferences: AppPreferences
        private set

    lateinit var modelManager: ModelManager
        private set

    lateinit var notesRepository: NotesRepository
        private set

    lateinit var asrEngine: TinyAsrEngine
        private set

    lateinit var dictationController: DictationController
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        modelManager = ModelManager(this)
        notesRepository = NotesRepository(this)
        asrEngine = TinyAsrEngine()
        dictationController = DictationController(
            context = this,
            engine = asrEngine,
            modelManager = modelManager,
            notesRepository = notesRepository
        )
    }

    override fun onTerminate() {
        asrEngine.release()
        super.onTerminate()
    }
}
